package cobresun.movieclub.app.reviews.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cobresun.movieclub.app.core.presentation.components.Avatar
import cobresun.movieclub.app.member.domain.Member

/**
 * Who added the work, in the review sheet's hero (web #619): "Added by Ann" with her
 * avatar, or "Set who added" when nobody is recorded; tapping opens the member picker,
 * which can also clear it (#630).
 */
@Composable
internal fun ReviewAddedBy(addedBy: Member?, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 32.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = "Change who added", onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (addedBy != null) {
            Avatar(addedBy.name, addedBy.imageUrl, size = 20.dp)
        }
        Text(
            if (addedBy != null) "Added by ${addedBy.name}" else "Set who added",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            Icons.Outlined.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(14.dp),
        )
    }
}
