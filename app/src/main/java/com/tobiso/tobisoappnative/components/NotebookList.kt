package com.tobiso.tobisoappnative.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tobiso.tobisoappnative.model.Category
import com.tobiso.tobisoappnative.model.Grade
import com.tobiso.tobisoappnative.model.PostSummaryResponse
import com.tobiso.tobisoappnative.screens.bestMatchGradeName
import com.tobiso.tobisoappnative.utils.categoryPath
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** "Podle témat / Sešit" switch on a root category (web CategoryList view-switch). */
@Composable
fun CategoryViewSwitch(notebook: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        SegmentedButton(selected = !notebook, onClick = { onChange(false) }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Podle témat") }
        SegmentedButton(selected = notebook, onClick = { onChange(true) }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Sešit") }
    }
}

private val dateFormat = DateTimeFormatter.ofPattern("d. M. yyyy")

/** Server times are UTC without an offset ("2026-11-29T19:11:27.1234567"). */
private fun formatUtc(iso: String?): String? = iso?.let {
    runCatching {
        LocalDateTime.parse(it.take(19)).atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.systemDefault()).format(dateFormat)
    }.getOrNull()
}

/** The "Sešit" view: every post of the category subtree, newest first, with its category path. */
@Composable
fun NotebookList(
    posts: List<PostSummaryResponse>,
    categories: List<Category>,
    grades: List<Grade>,
    selectedGradeId: Int?,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (posts.isEmpty()) {
        Text(
            "V sešitu zatím nic není.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 16.dp)
        )
        return
    }
    GroupedList(modifier) {
        posts.forEachIndexed { i, post ->
            if (i > 0) GroupedListDivider()
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(post.id) }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(post.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        categoryPath(post.categoryId, categories),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bestMatchGradeName(post.availableGradeNames, selectedGradeId, grades)?.let { GradeBadge(gradeName = it) }
                    formatUtc(listOfNotNull(post.lastEdit, post.lastFix).maxOrNull())?.let {
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
