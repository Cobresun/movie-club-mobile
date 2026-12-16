package cobresun.movieclub.app.club.data.repository

import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.core.domain.Club
import cobresun.movieclub.app.club.data.dto.ClubFeaturesPatchDto
import cobresun.movieclub.app.club.data.dto.ClubSettingsPatchDto
import cobresun.movieclub.app.club.data.mappers.toDomain
import cobresun.movieclub.app.club.data.mappers.toPreview
import cobresun.movieclub.app.core.data.ClubPreviews
import cobresun.movieclub.app.core.data.toClubFeatures
import cobresun.movieclub.app.club.data.network.ClubDataSource
import cobresun.movieclub.app.core.data.toRemote
import cobresun.movieclub.app.core.domain.ApiError
import cobresun.movieclub.app.club.domain.ClubFeatures
import cobresun.movieclub.app.club.domain.ClubRepository
import cobresun.movieclub.app.club.domain.InviteInfo
import cobresun.movieclub.app.core.data.OfflineKeys
import cobresun.movieclub.app.core.data.dto.ClubPreviewDto
import cobresun.movieclub.app.core.data.dto.ClubSettingsDto
import cobresun.movieclub.app.core.data.SessionCaches
import cobresun.movieclub.app.core.data.readThrough
import cobresun.movieclub.app.core.data.saved
import cobresun.movieclub.app.club.data.dto.MemberDto
import kotlinx.serialization.builtins.ListSerializer
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.map
import cobresun.movieclub.app.core.domain.onSuccess
import cobresun.movieclub.app.member.domain.Member
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow

class ClubRepositoryImpl(
    private val clubDataSource: ClubDataSource,
    private val caches: SessionCaches,
    private val previews: ClubPreviews,
) : ClubRepository {
    override suspend fun getMembers(clubSlug: String, refresh: Boolean): Result<List<Member>, DataError.Remote> =
        caches.members.get(clubSlug, refresh) {
            caches.offline.readThrough(OfflineKeys.members(clubSlug), membersSerializer) { clubDataSource.getMembers(clubSlug) }
                .map { dtos -> dtos.map { it.toDomain() } }
        }

    override suspend fun savedMembers(clubSlug: String): List<Member>? = caches.members.saved(clubSlug) {
        caches.offline.load(OfflineKeys.members(clubSlug), membersSerializer)?.map { it.toDomain() }
    }

    private val membersSerializer = ListSerializer(MemberDto.serializer())

    override suspend fun getClubPreview(clubSlug: String): Result<Club, DataError.Remote> =
        previews.fetch(clubSlug).map { Club(id = it.clubId, slug = it.slug, name = it.clubName, type = ClubType.from(it.type)) }

    override suspend fun generateInviteToken(clubSlug: String): Result<String, DataError.Remote> =
        clubDataSource.generateInviteToken(clubSlug).toRemote().map { it.token }

    override suspend fun leaveClub(clubSlug: String): Result<Unit, DataError.Remote> =
        clubDataSource.leaveClub(clubSlug).toRemote().onSuccess { caches.forgetClub(clubSlug) }

    override suspend fun removeMember(clubSlug: String, memberId: String): Result<Unit, DataError.Remote> =
        // Their scores leave the club's reviews with them.
        clubDataSource.removeMember(clubSlug, memberId).toRemote().onSuccess {
            caches.members.invalidate(clubSlug)
            caches.reviews.invalidate(clubSlug)
        }

    override suspend fun updateName(clubSlug: String, name: String): Result<Unit, ApiError> =
        clubDataSource.updateName(clubSlug, name.trim()).onSuccess { caches.clubs.invalidate(Unit) }

    override suspend fun updateSlug(clubSlug: String, newSlug: String): Result<String, ApiError> =
        clubDataSource.updateSlug(clubSlug, newSlug).map { it.slug }.onSuccess { caches.forgetClub(clubSlug) }

    // Settings ride on the club preview (web #657); the clubs list usually has them already.
    override suspend fun getFeatures(clubSlug: String, refresh: Boolean): Result<ClubFeatures, DataError.Remote> =
        caches.features.get(clubSlug, refresh) {
            previews.settings(clubSlug).map { it.features.toClubFeatures() }
        }

    override suspend fun savedFeatures(clubSlug: String): ClubFeatures? = caches.features.saved(clubSlug) {
        caches.offline.load(OfflineKeys.features(clubSlug), ClubSettingsDto.serializer())?.features?.toClubFeatures()
    }

    override fun observeFeatures(clubSlug: String): Flow<ClubFeatures> =
        flow { emitAll(caches.features.latest(clubSlug)) }.filterNotNull()

    override suspend fun updateFeatures(
        clubSlug: String,
        awards: Boolean?,
        funFacts: Boolean?,
    ): Result<ClubFeatures, DataError.Remote> =
        clubDataSource.updateSettings(
            clubSlug,
            ClubSettingsPatchDto(ClubFeaturesPatchDto(awards, funFacts))
        ).toRemote()
            .onSuccess { previews.rememberSettings(clubSlug, it) }
            .map { it.features.toClubFeatures() }

    override suspend fun getInviteInfo(token: String): Result<InviteInfo, ApiError> =
        clubDataSource.getInviteInfo(token)
            .onSuccess { invited.put(token, it.toPreview()) }
            .map { it.toDomain() }

    /** The previews of invites looked at, so a join knows the club's list id and settings at once. */
    private val invited = mutableMapOf<String, ClubPreviewDto>()

    override suspend fun joinClub(token: String): Result<Unit, ApiError> =
        clubDataSource.joinClub(token).onSuccess {
            invited.remove(token)?.let { previews.remember(it) }
            caches.clubs.invalidate(Unit)
        }
}
