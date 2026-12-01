package tv.kenley.workbench.core.auth

import org.junit.Assert.assertEquals
import org.junit.Test

class IdTokenClaimsTest {
  @Test
  fun readsSubjectAndName() {
    assertEquals(
      Account("person-1", "Kenley"),
      accountFromIdToken(idToken("""{"sub":"person-1","name":"Kenley","email":"k@example.com"}""")),
    )
  }

  @Test
  fun fallsBackToOtherNameClaims() {
    assertEquals(
      Account("person-1", "k@example.com"),
      accountFromIdToken(idToken("""{"sub":"person-1","name":" ","email":"k@example.com"}""")),
    )
    assertEquals(
      Account("person-1", "google_123"),
      accountFromIdToken(idToken("""{"sub":"person-1","cognito:username":"google_123"}""")),
    )
    assertEquals(
      Account("person-1", null),
      accountFromIdToken(idToken("""{"sub":"person-1","name":42}""")),
    )
  }

  @Test(expected = IllegalArgumentException::class)
  fun rejectsATokenWithoutSubject() {
    accountFromIdToken(idToken("""{"name":"Kenley"}"""))
  }

  @Test(expected = IllegalArgumentException::class)
  fun rejectsSomethingThatIsNotAJwt() {
    accountFromIdToken("not-a-jwt")
  }
}
