package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.CallSession
import com.example.data.model.Channel
import com.example.data.model.Chat
import com.example.data.model.Community
import com.example.data.model.StatusItem
import com.example.data.model.UserProfile
import com.example.ui.screens.status.ScopedStatusStrip
import com.example.ui.screens.status.StatusScreen
import com.example.ui.theme.SATMessengerTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ScopedStatusAndCallTimeoutTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun statusItem_resolvedScopeTypeAndIsScopedStatus() {
        val legacy = StatusItem(id = "s1", userId = "u1", scopeType = "")
        assertEquals(StatusItem.STATUS_SCOPE_PERSONAL, legacy.resolvedScopeType())
        assertFalse(legacy.isScopedStatus())

        val subgroup = StatusItem(id = "s2", userId = "u1", scopeType = "Subgroup", targetId = "g1")
        assertEquals(StatusItem.STATUS_SCOPE_GROUP, subgroup.resolvedScopeType())
        assertTrue(subgroup.isScopedStatus())

        val community = StatusItem(id = "s3", userId = "u1", scopeType = "COMMUNITY", targetId = "c1")
        assertEquals(StatusItem.STATUS_SCOPE_COMMUNITY, community.resolvedScopeType())
        assertTrue(community.isScopedStatus())

        val channel = StatusItem(id = "s4", userId = "u1", scopeType = "channel", targetId = "ch1")
        assertEquals(StatusItem.STATUS_SCOPE_CHANNEL, channel.resolvedScopeType())
        assertTrue(channel.isScopedStatus())
    }

    @Test
    fun statusItem_canDeleteRespectsAuthorAndAdmin() {
        val status = StatusItem(
            id = "s_ch",
            userId = "author_1",
            scopeType = StatusItem.STATUS_SCOPE_CHANNEL,
            targetId = "ch_1"
        )
        assertTrue(status.canDelete("author_1", isTargetAdmin = false))
        assertTrue(status.canDelete("admin_2", isTargetAdmin = true))
        assertFalse(status.canDelete("member_3", isTargetAdmin = false))
        assertFalse(status.canDelete("", isTargetAdmin = true))
    }

    @Test
    fun callSession_fiveMinuteNoResponseTimeoutCalculations() {
        assertEquals(300_000L, CallSession.CALL_NO_RESPONSE_TIMEOUT_MS)

        val nowMs = 1_700_000_000_000L
        val fourMinAgo = Timestamp(Date(nowMs - 4 * 60 * 1000L))
        val fiveMinAgo = Timestamp(Date(nowMs - 5 * 60 * 1000L))

        val stillRinging = CallSession(
            id = "call_1",
            status = "ringing",
            startedAt = fourMinAgo
        )
        assertFalse(stillRinging.hasExceededNoResponseTimeout(nowMs))
        assertEquals(60_000L, stillRinging.remainingNoResponseTimeoutMs(nowMs))

        val expiredRinging = CallSession(
            id = "call_2",
            status = "ringing",
            startedAt = fiveMinAgo
        )
        assertTrue(expiredRinging.hasExceededNoResponseTimeout(nowMs))
        assertEquals(0L, expiredRinging.remainingNoResponseTimeoutMs(nowMs))

        val activeCall = CallSession(
            id = "call_3",
            status = "active",
            startedAt = fiveMinAgo
        )
        assertFalse(activeCall.hasExceededNoResponseTimeout(nowMs))
        assertEquals(0L, activeCall.remainingNoResponseTimeoutMs(nowMs))
    }

    @Test
    fun scopedStatusStrip_channelNonAdminHidesPostButtonAndShowsAdminOnly() {
        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ScopedStatusStrip(
                        scopeType = StatusItem.STATUS_SCOPE_CHANNEL,
                        targetId = "ch_news",
                        targetName = "SAT News",
                        currentUserId = "member_1",
                        allStatuses = emptyList(),
                        canPost = false,
                        isTargetAdmin = false,
                        onPostStatus = { _, _, _ -> },
                        onDeleteStatus = {},
                        onMarkStatusViewed = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("scoped_status_strip_channel_ch_news").assertIsDisplayed()
        composeRule.onNodeWithText("Admin only").assertIsDisplayed()
        composeRule.onNodeWithTag("post_scoped_status_channel_ch_news").assertDoesNotExist()
    }

    @Test
    fun scopedStatusStrip_channelAdminSeesPostButton() {
        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ScopedStatusStrip(
                        scopeType = StatusItem.STATUS_SCOPE_CHANNEL,
                        targetId = "ch_news",
                        targetName = "SAT News",
                        currentUserId = "admin_1",
                        allStatuses = emptyList(),
                        canPost = true,
                        isTargetAdmin = true,
                        onPostStatus = { _, _, _ -> },
                        onDeleteStatus = {},
                        onMarkStatusViewed = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("post_scoped_status_channel_ch_news").assertIsDisplayed()
        composeRule.onNodeWithText("Admin only").assertIsDisplayed()
    }

    @Test
    fun scopedStatusStrip_groupMemberSeesEveryoneBadgeAndPostButton() {
        composeRule.setContent {
            SATMessengerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ScopedStatusStrip(
                        scopeType = StatusItem.STATUS_SCOPE_GROUP,
                        targetId = "grp_1",
                        targetName = "Engineering Subgroup",
                        currentUserId = "member_1",
                        allStatuses = emptyList(),
                        canPost = true,
                        isTargetAdmin = false,
                        onPostStatus = { _, _, _ -> },
                        onDeleteStatus = {},
                        onMarkStatusViewed = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("scoped_status_strip_group_grp_1").assertIsDisplayed()
        composeRule.onNodeWithText("Everyone").assertIsDisplayed()
        composeRule.onNodeWithTag("post_scoped_status_group_grp_1").assertIsDisplayed()
    }

    @Test
    fun statusScreen_showsFilterChipsAndAdminOnlyNoticeForNonAdminChannel() {
        val currentUser = UserProfile(userId = "user_member", displayName = "Taylor")
        val memberGroup = Chat(
            id = "grp_1",
            type = "group",
            name = "Field Ops",
            memberIds = listOf("user_member")
        )
        val nonAdminChannel = Channel(
            id = "ch_1",
            name = "Announcements",
            creatorId = "other_admin",
            adminIds = listOf("other_admin"),
            subscriberIds = listOf("user_member")
        )
        val nonAdminCommunity = Community(
            id = "com_1",
            name = "HQ Community",
            creatorId = "other_admin",
            adminIds = listOf("other_admin"),
            memberIds = listOf("user_member")
        )

        composeRule.setContent {
            SATMessengerTheme {
                StatusScreen(
                    currentUserId = currentUser.userId,
                    currentUserProfile = currentUser,
                    statuses = emptyList(),
                    onPostStatus = { _, _, _ -> },
                    onDeleteStatus = {},
                    onMarkStatusViewed = {},
                    onReplyToStatus = { _, _ -> },
                    chats = listOf(memberGroup),
                    communities = listOf(nonAdminCommunity),
                    channels = listOf(nonAdminChannel),
                    onPostScopedStatus = { _, _, _, _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("status_filter_chip_all").assertIsDisplayed()
        composeRule.onNodeWithTag("status_filter_chip_personal").assertIsDisplayed()
        composeRule.onNodeWithTag("status_scope_filter_row")
            .performScrollToNode(hasTestTag("status_filter_chip_group"))
        composeRule.onNodeWithTag("status_filter_chip_group").assertIsDisplayed()
        composeRule.onNodeWithTag("status_scope_filter_row")
            .performScrollToNode(hasTestTag("status_filter_chip_community"))
        composeRule.onNodeWithTag("status_filter_chip_community").assertIsDisplayed()
        composeRule.onNodeWithTag("status_scope_filter_row")
            .performScrollToNode(hasTestTag("status_filter_chip_channel"))
        composeRule.onNodeWithTag("status_filter_chip_channel").assertIsDisplayed()

        composeRule.onNodeWithTag("create_text_status_fab").performClick()
        composeRule.onNodeWithTag("create_status_scope_row")
            .performScrollToNode(hasTestTag("create_status_scope_channel"))
        composeRule.onNodeWithTag("create_status_scope_channel").performClick()
        composeRule.onNodeWithTag("status_scope_permission_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("create_status_scope_row")
            .performScrollToNode(hasTestTag("create_status_scope_group"))
        composeRule.onNodeWithTag("create_status_scope_group").performClick()
        composeRule.onNodeWithTag("create_status_target_grp_1").assertIsDisplayed()
    }
}
