package tv.kenley.workbench.core.network

import tv.kenley.workbench.core.auth.AccessTokenProvider

class FakeTokens(var token: String? = "token-1", var refreshed: String? = "token-2") :
  AccessTokenProvider {
  val rejected = mutableListOf<String>()

  override suspend fun accessToken(): String? = token

  override suspend fun refreshAfterRejection(rejected: String): String? {
    this.rejected += rejected
    return refreshed
  }
}
