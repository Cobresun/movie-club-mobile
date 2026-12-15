package cobresun.movieclub.app.club.data.mappers

import cobresun.movieclub.app.club.data.dto.InviteInfoDto
import cobresun.movieclub.app.club.data.dto.MemberDto
import cobresun.movieclub.app.club.domain.InviteInfo
import cobresun.movieclub.app.club.domain.MemberRole
import cobresun.movieclub.app.core.data.dto.ClubPreviewDto
import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.member.domain.Member

fun MemberDto.toDomain(): Member {
    return Member(
        id = id,
        email = email,
        name = name,
        imageUrl = image?.takeIf { it.isNotBlank() },
        role = if (role.equals("admin", ignoreCase = true)) MemberRole.ADMIN else MemberRole.MEMBER,
    )
}

fun InviteInfoDto.toDomain() = InviteInfo(clubId = clubId, clubName = clubName, slug = slug, type = ClubType.from(type))

/** The preview part of an invite, so joining can carry the club's list id and settings. */
fun InviteInfoDto.toPreview() = ClubPreviewDto(
    clubId = clubId,
    clubName = clubName,
    slug = slug,
    type = type,
    reviewsListId = reviewsListId,
    settings = settings,
)
