package com.example

import com.example.data.model.Chat
import com.example.data.model.UserProfile
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun userProfileAndChat_resolveUsername_neverShowsDefaultColleague() {
    val userWithDisplayName = UserProfile(
      userId = "u1",
      displayName = "Simbarashe Tembo",
      email = "simba@satlimited.com"
    )
    assertEquals("Simbarashe Tembo", userWithDisplayName.username)
    assertEquals("@simba", userWithDisplayName.usernameHandle)

    val userWithoutDisplayName = UserProfile(
      userId = "u2",
      displayName = "",
      email = "tembo.augustus@satlimited.com"
    )
    assertEquals("tembo.augustus", userWithoutDisplayName.username)
    assertEquals("@tembo.augustus", userWithoutDisplayName.usernameHandle)

    val directChat = Chat(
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
}

