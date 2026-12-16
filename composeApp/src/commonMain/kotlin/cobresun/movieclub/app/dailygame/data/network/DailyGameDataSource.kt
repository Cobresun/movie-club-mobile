package cobresun.movieclub.app.dailygame.data.network

import cobresun.movieclub.app.core.data.apiCall
import cobresun.movieclub.app.core.data.safeCall
import cobresun.movieclub.app.core.domain.ApiError
import cobresun.movieclub.app.core.domain.Constants.BASE_URL
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.dailygame.data.dto.DailyGameArchiveDto
import cobresun.movieclub.app.dailygame.data.dto.DailyGameCtaClickBodyDto
import cobresun.movieclub.app.dailygame.data.dto.DailyGameHistoryDto
import cobresun.movieclub.app.dailygame.data.dto.DailyGamePuzzleDto
import cobresun.movieclub.app.dailygame.data.dto.DailyGameResultBodyDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody

/** `/api/daily-game/:clubType/...` (web `netlify/functions/daily-game.ts`). */
@MustUseReturnValues
interface DailyGameDataSource {
    suspend fun getPuzzle(clubType: String, date: String): Result<DailyGamePuzzleDto, ApiError>
    suspend fun getArchive(clubType: String): Result<DailyGameArchiveDto, DataError.Remote>
    suspend fun getHistory(clubType: String): Result<DailyGameHistoryDto, DataError.Remote>
    suspend fun postResult(clubType: String, date: String, body: DailyGameResultBodyDto): Result<Unit, ApiError>
    suspend fun postCtaClick(clubType: String, date: String, body: DailyGameCtaClickBodyDto): Result<Unit, ApiError>
}

class KtorDailyGameDataSource(
    private val httpClient: HttpClient,
) : DailyGameDataSource {
    private fun game(clubType: String) = "$BASE_URL/api/daily-game/$clubType"

    // apiCall keeps the status: a 404 means "no puzzle that day" / "still warming up".
    override suspend fun getPuzzle(clubType: String, date: String): Result<DailyGamePuzzleDto, ApiError> =
        apiCall { httpClient.get("${game(clubType)}/$date") }

    override suspend fun getArchive(clubType: String): Result<DailyGameArchiveDto, DataError.Remote> =
        safeCall { httpClient.get("${game(clubType)}/archive") }

    override suspend fun getHistory(clubType: String): Result<DailyGameHistoryDto, DataError.Remote> =
        safeCall { httpClient.get("${game(clubType)}/history") }

    // The server answers these with an empty body.
    override suspend fun postResult(clubType: String, date: String, body: DailyGameResultBodyDto): Result<Unit, ApiError> =
        apiCall { httpClient.post("${game(clubType)}/$date/result") { setBody(body) } }

    override suspend fun postCtaClick(clubType: String, date: String, body: DailyGameCtaClickBodyDto): Result<Unit, ApiError> =
        apiCall { httpClient.post("${game(clubType)}/$date/cta-click") { setBody(body) } }
}
