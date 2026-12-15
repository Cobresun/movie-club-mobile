package cobresun.movieclub.app.lists.data.mappers

import cobresun.movieclub.app.core.data.dto.WorkListItemDto
import cobresun.movieclub.app.core.data.mappers.toWork
import cobresun.movieclub.app.lists.data.dto.SourcedListItemDto
import cobresun.movieclub.app.lists.data.dto.WorkListDto
import cobresun.movieclub.app.lists.data.dto.NextWorkDto
import cobresun.movieclub.app.lists.domain.ListedWork
import cobresun.movieclub.app.lists.domain.UpNext
import cobresun.movieclub.app.lists.domain.WorkList
import kotlinx.datetime.TimeZone

fun WorkListDto.toWorkList(): WorkList = WorkList(id = id, title = title, itemCount = itemCount)

fun SourcedListItemDto.toListedWork(timeZone: TimeZone = TimeZone.currentSystemDefault()): ListedWork = ListedWork(
    work = WorkListItemDto(id, type, title, createdDate, imageUrl, externalId, addedBy, externalData = externalData).toWork(timeZone),
    listId = sourceListId,
    listTitle = sourceListTitle,
)

fun NextWorkDto.toUpNext(timeZone: TimeZone = TimeZone.currentSystemDefault()): UpNext =
    UpNext(workId = workId, work = work?.takeIf { it.id == workId }?.toListedWork(timeZone))
