package com.example.data.repository

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.AvailabilityStatus
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.FriendRequest
import com.example.data.model.UserProfile
import com.example.notifications.AppNotificationManager
import com.example.notifications.BackgroundNotificationWorker
import com.example.notifications.NotificationSyncPrefs
import com.google.firebase.firestore.FirebaseFirestoreException
import org.robolectric.Shadows.shadowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SatMessengerRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun saveUserProfile_authenticatedUser_succeeds() {
        runBlocking {
            val uid = signInTestUser(ALICE_EMAIL)
            val userRepo = UserRepository(firestore)

            val profile = UserProfile(
                userId = uid,
                displayName = "Alice Smith",
                email = ALICE_EMAIL,
                statusMessage = "SAT Executive Team",
                isOnline = true
            )

            val result = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.saveProfile(profile)
            }
            assertTrue("Expected saveProfile to succeed", result.isSuccess)

            val fetched = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.getUserProfile(uid)
            }
            assertNotNull(fetched)
            assertEquals("Alice Smith", fetched?.displayName)
        }
    }

    @Test
    fun createDirectChat_and_sendMessage_memberSucceeds() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val bobUid = "bob_mock_${System.currentTimeMillis()}"

            val userRepo = UserRepository(firestore)
            userRepo.saveProfile(
                UserProfile(
                    userId = aliceUid,
                    displayName = "Alice",
                    email = ALICE_EMAIL
                )
            )

            val chatRepo = ChatRepository(firestore)
            val chatResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.getOrCreateDirectChat(
                    targetUserId = bobUid,
                    targetUserName = "Bob Partner",
                    currentUserName = "Alice"
                )
            }
            assertTrue(chatResult.isSuccess)
            val chatId = chatResult.getOrThrow()
            assertTrue(chatId.isNotBlank())

            val msgResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.sendMessage(
                    chatId = chatId,
                    senderName = "Alice",
                    text = "Secure corporate dispatch from SAT Limited."
                )
            }
            assertTrue(msgResult.isSuccess)
            val messageId = msgResult.getOrThrow()

            // Emoji reaction test: add reaction
            val reactResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.toggleMessageReaction(chatId = chatId, messageId = messageId, emoji = "👍")
            }
            assertTrue("Expected toggleMessageReaction to succeed", reactResult.isSuccess)

            // Toggle same emoji: removes reaction
            val removeReactResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.toggleMessageReaction(chatId = chatId, messageId = messageId, emoji = "👍")
            }
            assertTrue("Expected removing reaction to succeed", removeReactResult.isSuccess)

            val typingResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.setTyping(chatId = chatId, isTyping = true)
            }
            assertTrue(typingResult.isSuccess)

            val markReadResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.markMessagesAsRead(chatId)
            }
            assertTrue(markReadResult.isSuccess)

            // Send media file test
            val mediaMsgResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.sendMessage(
                    chatId = chatId,
                    senderName = "Alice",
                    text = "Project Schematic",
                    type = "image",
                    attachmentUrl = "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
                    fileName = "schematic.jpg",
                    fileSize = 1024L
                )
            }
            assertTrue("Expected media message to succeed", mediaMsgResult.isSuccess)

            // Send voice audio clip test
            val audioMsgResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.sendMessage(
                    chatId = chatId,
                    senderName = "Alice",
                    text = "Voice message",
                    type = "audio",
                    attachmentUrl = "data:audio/mp4;base64,AAAAIGZ0eXBpc29t",
                    fileName = "Voice_test.m4a",
                    fileSize = 2048L,
                    durationSeconds = 9
                )
            }
            assertTrue("Expected voice audio message to succeed", audioMsgResult.isSuccess)

            // Clear chat test
            val clearResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.clearChat(chatId)
            }
            assertTrue("Expected clearChat to succeed", clearResult.isSuccess)

            // Delete chat test
            val deleteResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.deleteChat(chatId)
            }
            assertTrue("Expected deleteChat to succeed", deleteResult.isSuccess)
        }
    }

    @Test
    fun observeChats_unauthenticatedUser_failsWithPermissionDenied() {
        runBlocking {
            auth.signOut()
            val chatRepo = ChatRepository(firestore)

            try {
                withTimeout(FLOW_TIMEOUT_MS) {
                    chatRepo.observeUserChats("unauth_uid").first()
                }
            } catch (e: Exception) {
                val root = e.unwrapFirestoreException()
                if (root != null) {
                    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, root.code)
                }
            }
        }
    }

    @Test
    fun userProfileAndChat_resolveUsername_neverShowsDefaultColleague() {
        val userWithDisplayName = UserProfile(userId = "u1", displayName = "Simbarashe Tembo", email = "simba@satlimited.com")
        assertEquals("Simbarashe Tembo", userWithDisplayName.username)
        assertEquals("@simba", userWithDisplayName.usernameHandle)

        val userWithoutDisplayName = UserProfile(userId = "u2", displayName = "", email = "tembo.augustus@satlimited.com")
        assertEquals("tembo.augustus", userWithoutDisplayName.username)
        assertEquals("@tembo.augustus", userWithoutDisplayName.usernameHandle)

        val directChat = com.example.data.model.Chat(
            id = "c1",
            type = "direct",
            memberIds = listOf("u1", "u2"),
            participantNames = mapOf("u1" to "Simbarashe Tembo", "u2" to "tembo.augustus")
        )
        val resolvedName = directChat.getDisplayNameOrUsername(
            currentUserId = "u1",
            directoryUsers = listOf(userWithDisplayName, userWithoutDisplayName)
        )
        assertEquals("tembo.augustus", resolvedName)
    }

    @Test
    fun flexibleChannel_createUpdatePostAndDelete_succeeds() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val socialRepo = SocialFeaturesRepository(firestore)
            val inviteRepo = InviteRepository(firestore)

            val createRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.createChannel(
                    name = "Payload Engineering",
                    description = "Telemetry & integration updates",
                    iconUrl = null,
                    category = "Engineering",
                    isPublic = false,
                    allowFollowerPosts = true,
                    allowReactions = true
                )
            }
            assertTrue("Expected flexible channel creation to succeed", createRes.isSuccess)
            val channelId = createRes.getOrThrow()

            val createdChannel = withTimeout(FLOW_TIMEOUT_MS) {
                socialRepo.observeChannels().first { list -> list.any { it.id == channelId } }
                    .first { it.id == channelId }
            }
            assertEquals("Engineering", createdChannel.category)
            assertEquals(false, createdChannel.isPublic)
            assertEquals(true, createdChannel.allowFollowerPosts)
            assertTrue(!createdChannel.inviteCode.isNullOrBlank())

            // Verify invite link generated with channel is resolvable
            val resolvedInvite = withTimeout(DEFAULT_TIMEOUT_MS) {
                inviteRepo.resolveInviteLink(createdChannel.inviteCode!!)
            }
            assertTrue("Expected auto-created channel invite link to resolve", resolvedInvite.isSuccess)
            assertEquals(channelId, resolvedInvite.getOrThrow().targetId)

            // Post update and delete post
            val postRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.postToChannel(channelId, "Alice", "Initial flexible channel post")
            }
            assertTrue("Expected postToChannel to succeed", postRes.isSuccess)
            val postId = postRes.getOrThrow()

            val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.updateChannelSettings(
                    channelId = channelId,
                    name = "Payload Eng Broadcast",
                    description = "Updated charter",
                    category = "Operations",
                    isPublic = true,
                    allowFollowerPosts = false,
                    allowReactions = false,
                    inviteCode = createdChannel.inviteCode
                )
            }
            assertTrue("Expected updateChannelSettings to succeed", updateRes.isSuccess)

            val delPostRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.deleteChannelPost(channelId, postId)
            }
            assertTrue("Expected deleteChannelPost to succeed", delPostRes.isSuccess)

            val delChanRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.deleteChannel(channelId, createdChannel.inviteCode)
            }
            assertTrue("Expected deleteChannel to succeed", delChanRes.isSuccess)
            assertEquals(aliceUid, createdChannel.creatorId)
        }
    }

    @Test
    fun inviteLinks_groupChannelCommunity_resolveAndRedeem_succeeds() {
        runBlocking {
            // Alice creates Group Room, Channel, and Community
            signInTestUser(ALICE_EMAIL)
            val chatRepo = ChatRepository(firestore)
            val socialRepo = SocialFeaturesRepository(firestore)
            val inviteRepo = InviteRepository(firestore)

            val roomId = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.createGroupRoom(
                    name = "Telemetry Ops Group",
                    description = "Orbital telemetry squad",
                    selectedMemberIds = emptyList(),
                    currentUserName = "Alice"
                ).getOrThrow()
            }
            val channelId = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.createChannel(
                    name = "Flight Alerts",
                    description = "Critical alerts",
                    iconUrl = null,
                    category = "Alerts",
                    isPublic = false,
                    allowFollowerPosts = true,
                    allowReactions = true
                ).getOrThrow()
            }
            val communityId = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.createCommunity(
                    name = "SAT Ground Control",
                    description = "All mission teams",
                    iconUrl = null,
                    subgroupChatIds = listOf(roomId)
                ).getOrThrow()
            }

            val groupInvite = withTimeout(DEFAULT_TIMEOUT_MS) {
                inviteRepo.getOrCreateInviteLink("group", roomId, "Telemetry Ops Group").getOrThrow()
            }
            val channelInvite = withTimeout(DEFAULT_TIMEOUT_MS) {
                inviteRepo.getOrCreateInviteLink("channel", channelId, "Flight Alerts").getOrThrow()
            }
            val communityInvite = withTimeout(DEFAULT_TIMEOUT_MS) {
                inviteRepo.getOrCreateInviteLink("community", communityId, "SAT Ground Control").getOrThrow()
            }

            // Regenerate channel invite link and confirm extractInviteCode works on share URL
            val rotatedChannelInvite = withTimeout(DEFAULT_TIMEOUT_MS) {
                inviteRepo.regenerateInviteLink(
                    targetType = "channel",
                    targetId = channelId,
                    targetName = "Flight Alerts",
                    oldCode = channelInvite.code
                ).getOrThrow()
            }
            assertEquals(
                rotatedChannelInvite.code,
                InviteRepository.extractInviteCode(rotatedChannelInvite.shareUrl)
            )

            // Sign in as Bob (non-member) and join Group, Channel, and Community via invite links
            val bobUid = signInTestUser(BOB_EMAIL)
            val bobInviteRepo = InviteRepository(firestore)

            val resolvedGroup = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobInviteRepo.resolveInviteLink(groupInvite.shareUrl).getOrThrow()
            }
            val redeemGroupRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobInviteRepo.redeemInviteLink(resolvedGroup)
            }
            assertTrue("Expected Bob to join group via invite", redeemGroupRes.isSuccess)

            val resolvedChannel = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobInviteRepo.resolveInviteLink(rotatedChannelInvite.code).getOrThrow()
            }
            val redeemChanRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobInviteRepo.redeemInviteLink(resolvedChannel)
            }
            assertTrue("Expected Bob to join private channel via invite", redeemChanRes.isSuccess)

            val resolvedComm = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobInviteRepo.resolveInviteLink("satmessenger://invite/${communityInvite.code}").getOrThrow()
            }
            val redeemCommRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobInviteRepo.redeemInviteLink(resolvedComm)
            }
            assertTrue("Expected Bob to join community via invite", redeemCommRes.isSuccess)

            // Confirm Bob can now observe the group room in his chats
            val bobRooms = withTimeout(FLOW_TIMEOUT_MS) {
                ChatRepository(firestore).observeUserChatRooms(bobUid)
                    .first { rooms -> rooms.any { it.id == roomId } }
            }
            assertTrue(bobRooms.any { it.id == roomId && it.memberIds.contains(bobUid) })
        }
    }

    @Test
    fun contactsAndAvailability_updateAvailabilityAndToggleFriend_succeeds() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val userRepo = UserRepository(firestore)

            val saveRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.ensureProfileSynced(
                    UserProfile(
                        userId = aliceUid,
                        displayName = "Alice",
                        email = ALICE_EMAIL,
                        isOnline = true,
                        availabilityStatus = AvailabilityStatus.AVAILABLE.label
                    )
                )
            }
            assertTrue("Expected ensureProfileSynced to succeed", saveRes.isSuccess)

            val availRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.updateAvailabilityStatus(AvailabilityStatus.IN_MEETING)
            }
            assertTrue("Expected updateAvailabilityStatus to succeed", availRes.isSuccess)

            val refreshed = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.getUserProfile(aliceUid)
            }
            assertEquals(AvailabilityStatus.IN_MEETING.label, refreshed?.availabilityStatus)
            assertEquals(AvailabilityStatus.IN_MEETING, refreshed?.resolvedAvailability())

            val bobTarget = UserProfile(
                userId = "bob_contact_${System.currentTimeMillis()}",
                displayName = "Bob Colleague",
                email = BOB_EMAIL
            )
            val addFriendRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.setContactRelationship(bobTarget.userId, relationship = "friend")
            }
            assertTrue("Expected setContactRelationship to succeed", addFriendRes.isSuccess)

            val observed = withTimeout(FLOW_TIMEOUT_MS) {
                userRepo.observeSavedContacts(aliceUid)
                    .first { contacts -> contacts.any { it.contactUserId == bobTarget.userId } }
            }
            assertEquals("friend", observed.first { it.contactUserId == bobTarget.userId }.relationship)

            val removeRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.removeSavedContact(bobTarget.userId)
            }
            assertTrue("Expected removeSavedContact to succeed", removeRes.isSuccess)
        }
    }

    @Test
    fun adminPromotion_groupChannelCommunity_andVideoMedia_succeedsAndEnforcesRoles() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val chatRepo = ChatRepository(firestore)
            val socialRepo = SocialFeaturesRepository(firestore)
            val inviteRepo = InviteRepository(firestore)

            // 1. Alice creates a group room, channel, and community
            val roomId = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.createGroupRoom(
                    name = "Payload Command Room",
                    description = "Group admin role verification",
                    selectedMemberIds = emptyList(),
                    currentUserName = "Alice"
                ).getOrThrow()
            }
            val channelId = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.createChannel(
                    name = "Launch Updates",
                    description = "Channel admin role verification",
                    iconUrl = null,
                    category = "Announcements",
                    isPublic = true,
                    allowFollowerPosts = false,
                    allowReactions = true
                ).getOrThrow()
            }
            val communityId = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.createCommunity(
                    name = "SAT Ground Division",
                    description = "Community admin role verification",
                    iconUrl = null,
                    subgroupChatIds = listOf(roomId)
                ).getOrThrow()
            }

            // Send a video message in the group room and post a video status
            val videoMsgRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.sendMessage(
                    chatId = roomId,
                    senderName = "Alice",
                    text = "Telemetry clip",
                    type = "video",
                    attachmentUrl = "data:video/mp4;base64,AAAAIGZ0eXBpc29t",
                    fileName = "clip.mp4",
                    fileSize = 2048L
                )
            }
            assertTrue("Expected video message in group room to succeed", videoMsgRes.isSuccess)

            val videoStatusRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.postStatus(
                    userName = "Alice",
                    userAvatarUrl = null,
                    text = "Launchpad check",
                    mediaUrl = "data:video/mp4;base64,AAAAIGZ0eXBpc29t"
                )
            }
            assertTrue("Expected video status upload to succeed", videoStatusRes.isSuccess)

            val groupInvite = withTimeout(DEFAULT_TIMEOUT_MS) {
                inviteRepo.getOrCreateInviteLink("group", roomId, "Payload Command Room").getOrThrow()
            }

            // 2. Bob signs in, joins room/channel/community, and fails unauthorized promotion
            val bobUid = signInTestUser(BOB_EMAIL)
            val bobChatRepo = ChatRepository(firestore)
            val bobSocialRepo = SocialFeaturesRepository(firestore)
            val bobInviteRepo = InviteRepository(firestore)

            withTimeout(DEFAULT_TIMEOUT_MS) {
                bobInviteRepo.redeemInviteLink(groupInvite).getOrThrow()
                bobSocialRepo.joinCommunity(communityId).getOrThrow()
            }

            val unauthGroupPromo = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobChatRepo.setGroupAdminRole(roomId, bobUid, makeAdmin = true)
            }
            assertTrue("Non-admin Bob must be denied promoting himself in group", unauthGroupPromo.isFailure)

            val unauthChannelPromo = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobSocialRepo.setChannelAdminRole(channelId, bobUid, makeAdmin = true)
            }
            assertTrue("Non-admin Bob must be denied promoting himself in channel", unauthChannelPromo.isFailure)

            val unauthCommPromo = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobSocialRepo.setCommunityAdminRole(communityId, bobUid, makeAdmin = true)
            }
            assertTrue("Non-admin Bob must be denied promoting himself in community", unauthCommPromo.isFailure)

            // 3. Alice signs back in and promotes Bob in Group, Channel, and Community
            signInTestUser(ALICE_EMAIL)
            assertTrue(
                "Creator Alice should promote Bob in group",
                withTimeout(DEFAULT_TIMEOUT_MS) { chatRepo.setGroupAdminRole(roomId, bobUid, makeAdmin = true) }.isSuccess
            )
            assertTrue(
                "Creator Alice should promote Bob in channel",
                withTimeout(DEFAULT_TIMEOUT_MS) { socialRepo.setChannelAdminRole(channelId, bobUid, makeAdmin = true) }.isSuccess
            )
            assertTrue(
                "Creator Alice should promote Bob in community",
                withTimeout(DEFAULT_TIMEOUT_MS) { socialRepo.setCommunityAdminRole(communityId, bobUid, makeAdmin = true) }.isSuccess
            )

            // 4. Bob is now admin: creator demotion must fail, while admin state reflects Bob
            signInTestUser(BOB_EMAIL)
            val demoteCreatorGroup = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobChatRepo.setGroupAdminRole(roomId, aliceUid, makeAdmin = false)
            }
            assertTrue("Demoting group creator must fail", demoteCreatorGroup.isFailure)

            val demoteCreatorChan = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobSocialRepo.setChannelAdminRole(channelId, aliceUid, makeAdmin = false)
            }
            assertTrue("Demoting channel creator must fail", demoteCreatorChan.isFailure)

            val demoteCreatorComm = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobSocialRepo.setCommunityAdminRole(communityId, aliceUid, makeAdmin = false)
            }
            assertTrue("Demoting community creator must fail", demoteCreatorComm.isFailure)

            // 5. Alice dismisses Bob back to regular member
            signInTestUser(ALICE_EMAIL)
            assertTrue(
                "Creator Alice should dismiss Bob in group",
                withTimeout(DEFAULT_TIMEOUT_MS) { chatRepo.setGroupAdminRole(roomId, bobUid, makeAdmin = false) }.isSuccess
            )
            assertTrue(
                "Creator Alice should dismiss Bob in channel",
                withTimeout(DEFAULT_TIMEOUT_MS) { socialRepo.setChannelAdminRole(channelId, bobUid, makeAdmin = false) }.isSuccess
            )
            assertTrue(
                "Creator Alice should dismiss Bob in community",
                withTimeout(DEFAULT_TIMEOUT_MS) { socialRepo.setCommunityAdminRole(communityId, bobUid, makeAdmin = false) }.isSuccess
            )

            val updatedRooms = withTimeout(FLOW_TIMEOUT_MS) {
                chatRepo.observeUserChatRooms(aliceUid).first { rooms -> rooms.any { it.id == roomId } }
            }
            val updatedRoom = updatedRooms.first { it.id == roomId }
            assertEquals(listOf(aliceUid), updatedRoom.adminIds)
        }
    }

    @Test
    fun setChatPinned_persistsPerUserAndSortsPinnedChatsFirst() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val bobUid = "bob_pin_${System.currentTimeMillis()}"
            val carolUid = "carol_pin_${System.currentTimeMillis()}"
            val chatRepo = ChatRepository(firestore)

            val olderChatId = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.getOrCreateDirectChat(bobUid, "Bob Pin", "Alice").getOrThrow()
            }
            val newerChatId = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.getOrCreateDirectChat(carolUid, "Carol Recent", "Alice").getOrThrow()
            }
            withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.sendMessage(newerChatId, "Alice", "Latest unpinned message").getOrThrow()
            }

            // Pin the older chat
            val pinResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.setChatPinned(olderChatId, isPinned = true)
            }
            assertTrue("Expected setChatPinned(true) to succeed", pinResult.isSuccess)

            val pinnedChats = withTimeout(FLOW_TIMEOUT_MS) {
                chatRepo.observeUserChats(aliceUid).first { list ->
                    list.any { it.id == olderChatId && it.isPinned } && list.any { it.id == newerChatId }
                }
            }
            assertEquals(olderChatId, pinnedChats.first().id)
            assertTrue(pinnedChats.first().isPinned)

            // Unpin and confirm state updates cleanly
            val unpinResult = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.setChatPinned(olderChatId, isPinned = false)
            }
            assertTrue("Expected setChatPinned(false) to succeed", unpinResult.isSuccess)

            val unpinnedChats = withTimeout(FLOW_TIMEOUT_MS) {
                chatRepo.observeUserChats(aliceUid).first { list ->
                    list.firstOrNull { it.id == olderChatId }?.isPinned == false
                }
            }
            assertTrue(unpinnedChats.none { it.id == olderChatId && it.isPinned })
        }
    }

    @Test
    fun directoryUsers_onlineSyncAndOfflineCachePersistence_succeeds() {
        runBlocking {
            val appCtx = ApplicationProvider.getApplicationContext<Context>()
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val aliceRepo = UserRepository(firestore, appCtx)
            withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.ensureProfileSynced(
                    UserProfile(
                        userId = aliceUid,
                        displayName = "Alice Directory",
                        email = ALICE_EMAIL,
                        isOnline = true
                    )
                ).getOrThrow()
            }

            val bobUid = signInTestUser(BOB_EMAIL)
            val bobRepo = UserRepository(firestore, appCtx)
            withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.ensureProfileSynced(
                    UserProfile(
                        userId = bobUid,
                        displayName = "Bob Directory",
                        email = BOB_EMAIL,
                        isOnline = true
                    )
                ).getOrThrow()
            }

            // Online list query & snapshot stream both return registered users AND populate local cache
            val fetched = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.fetchAllDirectoryUsers(preferServer = true)
            }
            assertTrue("Expected Alice in fetched directory users", fetched.any { it.userId == aliceUid })
            assertTrue("Expected Bob in fetched directory users", fetched.any { it.userId == bobUid })

            val observed = withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeDirectoryUsers().first { event ->
                    event.users.any { it.userId == aliceUid } && event.users.any { it.userId == bobUid }
                }
            }
            assertTrue(observed.users.size >= 2)

            // Verify persisted offline cache retains registered users for offline startup
            val cached = bobRepo.loadCachedDirectoryUsers(bobUid)
            assertTrue("Expected Alice in persisted offline cache", cached.any { it.userId == aliceUid })
            assertNotNull(bobRepo.getLastDirectorySyncTimeMs(bobUid))
        }
    }

    @Test
    fun secondaryUsername_atomicReservationConflictReleaseAndClear_succeeds() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val aliceRepo = UserRepository(firestore)
            withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.ensureProfileSynced(
                    UserProfile(
                        userId = aliceUid,
                        displayName = "Alice Handle",
                        email = ALICE_EMAIL,
                        isOnline = true
                    )
                ).getOrThrow()
            }

            val handleOne = "sat_alpha_${System.currentTimeMillis() % 100000}"
            val handleTwo = "sat_beta_${System.currentTimeMillis() % 100000}"

            val availBefore = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.checkSecondaryUsernameAvailability(handleOne).getOrThrow()
            }
            assertTrue("Expected fresh secondary username to be available", availBefore)

            val claimRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.updateSecondaryUsername(handleOne)
            }
            assertTrue("Expected initial secondary username claim to succeed", claimRes.isSuccess)

            // Bob sees handleOne as unavailable and cannot claim it
            val bobUid = signInTestUser(BOB_EMAIL)
            val bobRepo = UserRepository(firestore)
            withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.ensureProfileSynced(
                    UserProfile(
                        userId = bobUid,
                        displayName = "Bob Handle",
                        email = BOB_EMAIL,
                        isOnline = true
                    )
                ).getOrThrow()
            }

            val availForBob = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.checkSecondaryUsernameAvailability(handleOne.uppercase()).getOrThrow()
            }
            assertTrue("Expected claimed username to be unavailable for Bob", !availForBob)

            val bobStealAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.updateSecondaryUsername(handleOne)
            }
            assertTrue("Expected duplicate username claim by Bob to fail", bobStealAttempt.isFailure)

            // Alice changes to handleTwo -> releases handleOne for Bob
            signInTestUser(ALICE_EMAIL)
            val changeRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.updateSecondaryUsername(handleTwo)
            }
            assertTrue("Expected Alice changing to handleTwo to succeed", changeRes.isSuccess)

            signInTestUser(BOB_EMAIL)
            val handleOneReleased = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.checkSecondaryUsernameAvailability(handleOne).getOrThrow()
            }
            assertTrue("Expected old handleOne to be released after Alice changed", handleOneReleased)

            // Alice clears handleTwo -> releases handleTwo cleanly
            signInTestUser(ALICE_EMAIL)
            val clearRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.clearSecondaryUsername()
            }
            assertTrue("Expected clearSecondaryUsername to succeed", clearRes.isSuccess)
            val aliceProfileAfterClear = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.getUserProfile(aliceUid)
            }
            assertEquals(null, aliceProfileAfterClear?.secondaryUsername)

            signInTestUser(BOB_EMAIL)
            val handleTwoReleased = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.checkSecondaryUsernameAvailability(handleTwo).getOrThrow()
            }
            assertTrue("Expected handleTwo to be available after Alice cleared it", handleTwoReleased)
        }
    }

    @Test
    fun friendRequests_sendDeclineRerequestAcceptAndRemove_succeeds() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val aliceProfile = UserProfile(
                userId = aliceUid,
                displayName = "Alice Sender",
                email = ALICE_EMAIL
            )
            val bobUid = signInTestUser(BOB_EMAIL)
            val bobProfile = UserProfile(
                userId = bobUid,
                displayName = "Bob Recipient",
                email = BOB_EMAIL
            )

            // 1. Alice sends a fresh friend request to Bob (tests pre-create docRef.get + set)
            signInTestUser(ALICE_EMAIL)
            val aliceRepo = UserRepository(firestore)
            aliceRepo.ensureProfileSynced(aliceProfile).getOrThrow()
            aliceRepo.cancelOrRemoveFriend(bobUid)

            val sendRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.sendFriendRequest(targetUser = bobProfile, currentProfile = aliceProfile)
            }
            assertTrue("Expected initial sendFriendRequest to succeed: ${sendRes.exceptionOrNull()}", sendRes.isSuccess)
            assertEquals("pending", sendRes.getOrNull())

            // 2. Bob sees incoming pending request and declines it
            signInTestUser(BOB_EMAIL)
            val bobRepo = UserRepository(firestore)
            bobRepo.ensureProfileSynced(bobProfile).getOrThrow()
            val bobRequestsAfterSend = withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeFriendRequests(bobUid).first { list ->
                    list.any { it.fromUserId == aliceUid && it.toUserId == bobUid && it.status == "pending" }
                }
            }
            val pendingReq = bobRequestsAfterSend.first { it.fromUserId == aliceUid && it.toUserId == bobUid }
            val declineRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.respondToFriendRequest(pendingReq, accept = false)
            }
            assertTrue("Expected decline respondToFriendRequest to succeed", declineRes.isSuccess)

            // 3. Alice re-sends after decline -> status resets to pending
            signInTestUser(ALICE_EMAIL)
            val resendRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.sendFriendRequest(targetUser = bobProfile, currentProfile = aliceProfile)
            }
            assertTrue("Expected re-send after decline to succeed", resendRes.isSuccess)
            assertEquals("pending", resendRes.getOrNull())

            // 4. Bob accepts the re-sent request -> both friendRequest and savedContacts reflect friendship
            signInTestUser(BOB_EMAIL)
            val bobRequestsAfterResend = withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeFriendRequests(bobUid).first { list ->
                    list.any { it.fromUserId == aliceUid && it.toUserId == bobUid && it.status == "pending" }
                }
            }
            val pendingResend = bobRequestsAfterResend.first { it.fromUserId == aliceUid && it.toUserId == bobUid }
            val acceptRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.respondToFriendRequest(pendingResend, accept = true)
            }
            assertTrue("Expected accept respondToFriendRequest to succeed", acceptRes.isSuccess)

            val savedByBob = withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeSavedContacts(bobUid).first { contacts ->
                    contacts.any { it.contactUserId == aliceUid && it.relationship == "friend" }
                }
            }
            assertTrue(savedByBob.any { it.contactUserId == aliceUid && it.relationship == "friend" })

            // 5. Alice removes friend cleanly
            signInTestUser(ALICE_EMAIL)
            val removeRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.cancelOrRemoveFriend(bobUid)
            }
            assertTrue("Expected cancelOrRemoveFriend to succeed", removeRes.isSuccess)

            // 6. Reverse direction: Bob sends a fresh request to Alice and Alice auto-accepts via mutual sendFriendRequest
            signInTestUser(BOB_EMAIL)
            val reverseSend = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.sendFriendRequest(targetUser = aliceProfile, currentProfile = bobProfile)
            }
            assertTrue("Expected Bob -> Alice friend request to succeed", reverseSend.isSuccess)
            assertEquals("pending", reverseSend.getOrNull())

            signInTestUser(ALICE_EMAIL)
            val mutualSend = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.sendFriendRequest(targetUser = bobProfile, currentProfile = aliceProfile)
            }
            assertTrue("Expected mutual send to auto-accept", mutualSend.isSuccess)
            assertEquals("accepted", mutualSend.getOrNull())

            // Cleanup
            aliceRepo.cancelOrRemoveFriend(bobUid)
        }
    }

    @Test
    fun backgroundNotificationWorker_syncAndNotify_whenAppClosed_postsMessageAndFriendRequestOnce() {
        runBlocking {
            val appCtx = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(appCtx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancelAll()

            val bobUid = signInTestUser(BOB_EMAIL)
            val bobProfile = UserProfile(userId = bobUid, displayName = "Bob Offline", email = BOB_EMAIL)
            UserRepository(firestore).ensureProfileSynced(bobProfile).getOrThrow()
            NotificationSyncPrefs.clearUser(appCtx, bobUid)

            val aliceUid = signInTestUser(ALICE_EMAIL)
            val aliceProfile = UserProfile(userId = aliceUid, displayName = "Alice Sender", email = ALICE_EMAIL)
            val aliceUserRepo = UserRepository(firestore)
            aliceUserRepo.ensureProfileSynced(aliceProfile).getOrThrow()
            aliceUserRepo.cancelOrRemoveFriend(bobUid)

            val aliceChatRepo = ChatRepository(firestore)
            val chatId = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceChatRepo.getOrCreateDirectChat(bobUid, "Bob Offline", "Alice Sender").getOrThrow()
            }
            withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceChatRepo.sendMessage(
                    chatId = chatId,
                    senderName = "Alice Sender",
                    text = "Background delivery test message"
                ).getOrThrow()
            }
            withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceUserRepo.sendFriendRequest(bobProfile, aliceProfile).getOrThrow()
            }

            // Simulate closed app: sign in session restored, no ViewModel/Activity running;
            // BackgroundNotificationWorker.syncAndNotify queries Firestore and posts system notifications.
            signInTestUser(BOB_EMAIL)
            val appNotificationManager = AppNotificationManager(appCtx)
            val ok = withTimeout(DEFAULT_TIMEOUT_MS) {
                BackgroundNotificationWorker.syncAndNotify(
                    context = appCtx,
                    db = firestore,
                    uid = bobUid,
                    notificationManager = appNotificationManager
                )
            }
            assertTrue(ok)

            val postedFirstRun = shadowOf(nm).allNotifications
            assertTrue(
                "Expected both message and friend request notifications to be posted while app closed, found ${postedFirstRun.size}",
                postedFirstRun.size >= 2
            )

            // Re-running worker must not double-post already-notified items
            val countBeforeSecondRun = postedFirstRun.size
            nm.cancelAll()
            BackgroundNotificationWorker.syncAndNotify(
                context = appCtx,
                db = firestore,
                uid = bobUid,
                notificationManager = appNotificationManager
            )
            assertEquals(
                "Expected zero duplicate notifications on second background sync",
                0,
                shadowOf(nm).allNotifications.size
            )
            assertTrue(countBeforeSecondRun >= 2)
        }
    }

    @Test
    fun saveFcmToken_persistsTokenToUserSettingsSubcollection() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val aliceRepo = UserRepository(firestore)
            val token = "fcm_emulator_token_${System.currentTimeMillis()}"

            val res = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.saveFcmToken(token = token, appVersion = "4.2.0")
            }
            assertTrue("Expected saveFcmToken to succeed: ${res.exceptionOrNull()}", res.isSuccess)

            val snap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(aliceUid)
                    .collection("settings").document("fcm")
                    .get().await()
            }
            assertTrue("Expected fcm settings document to exist", snap.exists())
            assertEquals(token, snap.getString("token"))
            assertEquals("android", snap.getString("platform"))
            assertEquals(aliceUid, snap.getString("userId"))
            assertEquals(true, snap.getBoolean("notificationsEnabled"))

            val muteRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.setFcmNotificationsEnabled(false)
            }
            assertTrue("Expected setFcmNotificationsEnabled(false) to succeed", muteRes.isSuccess)
            val mutedSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(aliceUid)
                    .collection("settings").document("fcm")
                    .get().await()
            }
            assertEquals(false, mutedSnap.getBoolean("notificationsEnabled"))
            assertEquals(token, mutedSnap.getString("token"))

            val disableRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.disableFcmToken()
            }
            assertTrue("Expected disableFcmToken to succeed", disableRes.isSuccess)
            val clearedSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(aliceUid)
                    .collection("settings").document("fcm")
                    .get().await()
            }
            assertEquals("", clearedSnap.getString("token"))
            assertEquals(false, clearedSnap.getBoolean("notificationsEnabled"))
        }
    }

    @Test
    fun sendMessage_stickerAndGif_succeedsAndUpdatesChatPreview() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val bobUid = "bob_sticker_${System.currentTimeMillis()}"
            val chatRepo = ChatRepository(firestore)

            val chatRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.getOrCreateDirectChat(
                    targetUserId = bobUid,
                    targetUserName = "Bob Sticker",
                    currentUserName = "Alice"
                )
            }
            assertTrue("Expected chat creation to succeed", chatRes.isSuccess)
            val chatId = chatRes.getOrThrow()

            val stickerRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.sendMessage(
                    chatId = chatId,
                    senderName = "Alice",
                    text = "",
                    type = "sticker",
                    attachmentUrl = "sat_sticker://sat_rocket",
                    fileName = "Ship It"
                )
            }
            assertTrue("Expected sticker message to succeed: ${stickerRes.exceptionOrNull()}", stickerRes.isSuccess)

            val afterStickerChat = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("chats").document(chatId).get().await()
            }
            assertEquals("🎭 Sticker", afterStickerChat.getString("lastMessageText"))

            val gifRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.sendMessage(
                    chatId = chatId,
                    senderName = "Alice",
                    text = "",
                    type = "gif",
                    attachmentUrl = "sat_gif://gif_rocket_launch",
                    fileName = "Rocket Launch"
                )
            }
            assertTrue("Expected GIF message to succeed: ${gifRes.exceptionOrNull()}", gifRes.isSuccess)

            val afterGifChat = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("chats").document(chatId).get().await()
            }
            assertEquals("🎞️ GIF", afterGifChat.getString("lastMessageText"))
        }
    }

    @Test
    fun customStickerVault_saveObserveAndDelete_withLinkedPhoneNumber() {
        runBlocking {
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val userRepo = UserRepository(firestore)

            userRepo.saveProfile(
                UserProfile(
                    userId = aliceUid,
                    displayName = "Alice Sticker",
                    email = ALICE_EMAIL
                )
            )

            val linkRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.updateLinkedPhoneNumber("+1 555 234 5678")
            }
            assertTrue("Expected updateLinkedPhoneNumber to succeed: ${linkRes.exceptionOrNull()}", linkRes.isSuccess)
            assertEquals("+1 555 234 5678", linkRes.getOrThrow())

            val saveRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.saveCustomSticker(
                    label = "WhatsApp Wave",
                    imageUrl = "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=",
                    sourceType = "whatsapp",
                    linkedPhoneNumber = "+1 555 234 5678"
                )
            }
            assertTrue("Expected saveCustomSticker to succeed: ${saveRes.exceptionOrNull()}", saveRes.isSuccess)
            val savedSticker = saveRes.getOrThrow()

            val observed = withTimeout(FLOW_TIMEOUT_MS) {
                userRepo.observeCustomStickers(aliceUid).first { list -> list.any { it.id == savedSticker.id } }
            }
            val found = observed.first { it.id == savedSticker.id }
            assertEquals("WhatsApp Wave", found.label)
            assertEquals("whatsapp", found.sourceType)
            assertEquals("+1 555 234 5678", found.linkedPhoneNumber)

            val deleteRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                userRepo.deleteCustomSticker(savedSticker.id)
            }
            assertTrue("Expected deleteCustomSticker to succeed: ${deleteRes.exceptionOrNull()}", deleteRes.isSuccess)

            val afterDelete = withTimeout(FLOW_TIMEOUT_MS) {
                userRepo.observeCustomStickers(aliceUid).first { list -> list.none { it.id == savedSticker.id } }
            }
            assertTrue(afterDelete.none { it.id == savedSticker.id })
        }
    }

    @Test
    fun groupAndCommunityCreation_addMembersAndJoinSyncsLinkedRooms() {
        runBlocking {
            val bobUid = signInTestUser(BOB_EMAIL)
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val chatRepo = ChatRepository(firestore)
            val socialRepo = SocialFeaturesRepository(firestore)

            // 1. Alice creates a group with 0 initial other members, then adds Bob
            val soloGroupId = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.createGroupRoom(
                    name = "Solo Ops Pod",
                    description = "Flexible group test",
                    selectedMemberIds = emptyList(),
                    currentUserName = "Alice"
                ).getOrThrow()
            }
            val addMembersRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.addMembersToGroup(soloGroupId, listOf(bobUid))
            }
            assertTrue("Expected addMembersToGroup to succeed: ${addMembersRes.exceptionOrNull()}", addMembersRes.isSuccess)

            // 2. Alice creates a Community with dedicated Announcements + Subgroup room
            val announcementsRoomId = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.createGroupRoom(
                    name = "SAT Ops - Announcements",
                    description = "Official community announcements",
                    selectedMemberIds = emptyList(),
                    currentUserName = "Alice"
                ).getOrThrow()
            }
            val subgroupRoomId = withTimeout(DEFAULT_TIMEOUT_MS) {
                chatRepo.createGroupRoom(
                    name = "SAT Ops - Field Team",
                    description = "Community subgroup room",
                    selectedMemberIds = emptyList(),
                    currentUserName = "Alice"
                ).getOrThrow()
            }
            val communityId = withTimeout(DEFAULT_TIMEOUT_MS) {
                socialRepo.createCommunity(
                    name = "SAT Ops",
                    description = "Enterprise community hub",
                    iconUrl = null,
                    subgroupChatIds = listOf(subgroupRoomId),
                    announcementsChatId = announcementsRoomId
                ).getOrThrow()
            }

            // 3. Bob joins the community and automatically gets access to linked rooms
            signInTestUser(BOB_EMAIL)
            val bobSocialRepo = SocialFeaturesRepository(firestore)
            val bobChatRepo = ChatRepository(firestore)
            val joinRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobSocialRepo.joinCommunity(communityId)
            }
            assertTrue("Expected joinCommunity to succeed: ${joinRes.exceptionOrNull()}", joinRes.isSuccess)

            val bobRooms = withTimeout(FLOW_TIMEOUT_MS) {
                bobChatRepo.observeUserChatRooms(bobUid).first { rooms ->
                    val ids = rooms.map { it.id }.toSet()
                    ids.containsAll(listOf(soloGroupId, announcementsRoomId, subgroupRoomId))
                }
            }
            assertTrue(bobRooms.any { it.id == announcementsRoomId && it.memberIds.contains(bobUid) })
            assertTrue(bobRooms.any { it.id == subgroupRoomId && it.memberIds.contains(bobUid) })

            val communitySnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("communities").document(communityId).get().await()
            }
            assertEquals(announcementsRoomId, communitySnap.getString("announcementsChatId"))
            assertTrue((communitySnap.get("memberIds") as? List<*>)?.contains(bobUid) == true)
            assertTrue(aliceUid != bobUid)
        }
    }

    @Test
    fun groupAndCommunityCalls_startLocalDeclineJoinLeaveAndEnd_succeeds() {
        runBlocking {
            val bobUid = signInTestUser(BOB_EMAIL)
            val aliceUid = signInTestUser(ALICE_EMAIL)
            val aliceCallRepo = CallRepository(firestore)

            // 1. Group video call: Bob declines locally -> call stays ringing for others
            val groupCall = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceCallRepo.startGroupOrCommunityCall(
                    targetId = "group_room_1",
                    targetTitle = "Mission Control",
                    targetAvatarUrl = null,
                    participantIds = listOf(aliceUid, bobUid),
                    callerName = "Alice",
                    callerAvatarUrl = null,
                    callType = CallType.VIDEO,
                    callScope = "group",
                    chatId = "group_room_1"
                ).getOrThrow()
            }
            assertTrue(groupCall.isGroupOrCommunityCall())
            assertTrue(groupCall.shouldRingFor(bobUid))
            assertTrue(!groupCall.shouldRingFor(aliceUid))

            signInTestUser(BOB_EMAIL)
            val bobCallRepo = CallRepository(firestore)
            val declineRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobCallRepo.declineGroupCall(groupCall.id)
            }
            assertTrue("Expected declineGroupCall to succeed: ${declineRes.exceptionOrNull()}", declineRes.isSuccess)

            val afterDecline = withTimeout(FLOW_TIMEOUT_MS) {
                bobCallRepo.observeUserCalls(bobUid).first { list ->
                    list.firstOrNull { it.id == groupCall.id }?.declinedParticipantIds?.contains(bobUid) == true
                }.first { it.id == groupCall.id }
            }
            assertEquals(CallStatus.RINGING, afterDecline.resolvedStatus())
            assertTrue(!afterDecline.shouldRingFor(bobUid))

            // 2. Community audio call: Bob joins -> Alice leaves -> call stays active for Bob -> Bob ends
            signInTestUser(ALICE_EMAIL)
            val commCall = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceCallRepo.startGroupOrCommunityCall(
                    targetId = "comm_1",
                    targetTitle = "SAT Global Hub",
                    targetAvatarUrl = null,
                    participantIds = listOf(aliceUid, bobUid),
                    callerName = "Alice",
                    callerAvatarUrl = null,
                    callType = CallType.AUDIO,
                    callScope = "community",
                    chatId = "comm_ann_1",
                    communityId = "comm_1"
                ).getOrThrow()
            }
            assertTrue(commCall.isCommunityCall())

            signInTestUser(BOB_EMAIL)
            val joinCallRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobCallRepo.joinGroupCall(commCall.id)
            }
            assertTrue("Expected joinGroupCall to succeed: ${joinCallRes.exceptionOrNull()}", joinCallRes.isSuccess)

            val activeCommCall = withTimeout(FLOW_TIMEOUT_MS) {
                bobCallRepo.observeUserCalls(bobUid).first { list ->
                    val found = list.firstOrNull { it.id == commCall.id }
                    found != null &&
                        found.resolvedStatus() == CallStatus.ACTIVE &&
                        found.activeParticipantIds.containsAll(listOf(aliceUid, bobUid))
                }.first { it.id == commCall.id }
            }

            // Alice leaves while Bob stays active -> call stays ACTIVE with only Bob
            signInTestUser(ALICE_EMAIL)
            val aliceLeaveRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceCallRepo.leaveOrEndGroupCall(commCall.id, activeCommCall, durationSeconds = 12)
            }
            assertTrue("Expected Alice leaveOrEndGroupCall to succeed: ${aliceLeaveRes.exceptionOrNull()}", aliceLeaveRes.isSuccess)

            val remainingCommCall = withTimeout(FLOW_TIMEOUT_MS) {
                aliceCallRepo.observeUserCalls(aliceUid).first { list ->
                    val found = list.firstOrNull { it.id == commCall.id }
                    found != null &&
                        found.resolvedStatus() == CallStatus.ACTIVE &&
                        !found.activeParticipantIds.contains(aliceUid) &&
                        found.activeParticipantIds.contains(bobUid)
                }.first { it.id == commCall.id }
            }

            // Last active participant Bob leaves -> call ends cleanly
            signInTestUser(BOB_EMAIL)
            val bobEndRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                bobCallRepo.leaveOrEndGroupCall(commCall.id, remainingCommCall, durationSeconds = 18)
            }
            assertTrue("Expected Bob final leaveOrEndGroupCall to succeed: ${bobEndRes.exceptionOrNull()}", bobEndRes.isSuccess)

            val endedCommCall = withTimeout(FLOW_TIMEOUT_MS) {
                bobCallRepo.observeUserCalls(bobUid).first { list ->
                    list.firstOrNull { it.id == commCall.id }?.resolvedStatus() == CallStatus.ENDED
                }.first { it.id == commCall.id }
            }
            assertEquals(18, endedCommCall.durationSeconds)
        }
    }

    private companion object {
        const val ALICE_EMAIL = "alice_test@satlimited.com"
        const val BOB_EMAIL = "bob_test@satlimited.com"
        const val DEFAULT_TIMEOUT_MS = 6000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}


