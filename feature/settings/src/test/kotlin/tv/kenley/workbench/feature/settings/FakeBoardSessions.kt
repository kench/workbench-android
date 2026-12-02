package tv.kenley.workbench.feature.settings

import tv.kenley.workbench.core.local.BoardAccess
import tv.kenley.workbench.core.local.BoardSessions
import tv.kenley.workbench.core.local.LocalBoard

/** Answers [check] with [checked] and [signIn] with [signedIn]; records what was asked. */
class FakeBoardSessions(
  var checked: BoardAccess = BoardAccess.NoPassword,
  var signedIn: BoardAccess = BoardAccess.SignedIn,
) : BoardSessions {
  val calls = mutableListOf<String>()

  override suspend fun signIn(board: LocalBoard, password: String): BoardAccess {
    calls += "signIn ${board.name} $password"
    return signedIn
  }

  override suspend fun check(board: LocalBoard): BoardAccess {
    calls += "check ${board.name}"
    return checked
  }

  override suspend fun forget(board: LocalBoard) {
    calls += "forget ${board.name}"
  }
}
