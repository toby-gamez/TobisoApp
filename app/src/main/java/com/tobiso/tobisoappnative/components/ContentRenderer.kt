package com.tobiso.tobisoappnative.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontFamily
import com.tobiso.tobisoappnative.components.graph.FlowchartView
import com.tobiso.tobisoappnative.components.graph.GraphView
import com.tobiso.tobisoappnative.components.graph.VennView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.tobiso.tobisoappnative.model.Addendum
import com.tobiso.tobisoappnative.model.Post
import com.tobiso.tobisoappnative.navigation.VideoPlayerRoute

@Composable
fun ContentRenderer(
    contentElements: List<ContentElement>,
    isOffline: Boolean,
    posts: List<Post>,
    addendums: List<Addendum>,
    navController: NavController,
    onAddendumSelected: (Addendum) -> Unit,
    showImagePaths: Boolean = false,
    onPersonSelected: (String) -> Unit = {}
) {
    // Backwards-compatible single-entry API: render as column of elements
    Column(modifier = Modifier.fillMaxWidth()) {
        contentElements.forEach { element ->
            ElementRenderer(
                element = element,
                isOffline = isOffline,
                posts = posts,
                addendums = addendums,
                navController = navController,
                onAddendumSelected = onAddendumSelected,
                showImagePaths = showImagePaths,
                onPersonSelected = onPersonSelected
            )
        }
    }
}

@Composable
fun ElementRenderer(
    element: ContentElement,
    isOffline: Boolean,
    posts: List<Post>,
    addendums: List<Addendum>,
    navController: NavController,
    onAddendumSelected: (Addendum) -> Unit,
    showImagePaths: Boolean = false,
    onPersonSelected: (String) -> Unit = {}
) {
    when (element) {
        is ContentElement.Intra -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium)
                    .padding(12.dp)
            ) {
                Text(text = element.text, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground))
            }
        }
        is ContentElement.Heading -> { 
            val linkColor = MaterialTheme.colorScheme.primary
            val annotated = remember(element.parts, linkColor) { buildAnnotatedStringFromParts(element.parts, linkColor) }
            val style = when (element.level) {
                1 -> MaterialTheme.typography.headlineLarge
                2 -> MaterialTheme.typography.headlineMedium
                3 -> MaterialTheme.typography.headlineSmall
                else -> MaterialTheme.typography.titleMedium
            }
            Text(text = annotated, style = style.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        }
        is ContentElement.Callout -> {
            val tip = element.kind == CalloutKind.Tip
            val container = if (tip) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
            val onContainer = if (tip) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .background(container, shape = MaterialTheme.shapes.large)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (tip) Icons.Rounded.Lightbulb else Icons.Rounded.Info,
                    contentDescription = null,
                    tint = onContainer
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = element.kind.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = onContainer,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    element.children.forEach { child ->
                        ElementRenderer(child, isOffline, posts, addendums, navController, onAddendumSelected, showImagePaths, onPersonSelected)
                    }
                }
            }
        }
        is ContentElement.Paragraph -> RenderParagraph(element, isOffline, posts, addendums, navController, onAddendumSelected, onPersonSelected)
        is ContentElement.InlineText -> RenderInlineText(element, isOffline, posts, addendums, navController, onAddendumSelected, onPersonSelected)
        is ContentElement.BulletList -> RenderBulletList(element, isOffline, posts, addendums, navController, onAddendumSelected, onPersonSelected)
        is ContentElement.NumberedList -> {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                element.items.forEachIndexed { idx, item ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.Top, modifier = Modifier.padding(start = 16.dp, bottom = 4.dp)) {
                        Text("${idx + 1}.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp, top = 2.dp))
                        RichLine(item, MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), isOffline, posts, addendums, navController, onAddendumSelected, onPersonSelected, Modifier.weight(1f))
                    }
                }
            }
        }
        is ContentElement.CodeBlock -> {
            Box(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small).padding(12.dp)) {
                val codeStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, color = MaterialTheme.colorScheme.onBackground)
                if (element.code.none { it == '/' }) {
                    Text(text = element.code, style = codeStyle)
                } else {
                    // Lines with fractions (1/2, {a+b}/{c}) are rendered through the inline renderer; the rest stay plain text.
                    Column {
                        element.code.split("\n").forEach { line ->
                            val indent = line.takeWhile { it == ' ' || it == '\t' }
                            val parts = remember(line) { parseCodeSpan(line.drop(indent.length)) }
                            if (hasFraction(parts)) {
                                Row {
                                    if (indent.isNotEmpty()) Text(text = indent, style = codeStyle)
                                    RenderInlinePartsRow(parts = parts, style = codeStyle, linkColor = Color.Unspecified)
                                }
                            } else {
                                Text(text = line.ifEmpty { " " }, style = codeStyle)
                            }
                        }
                    }
                }
            }
        }
        is ContentElement.BlockQuote -> { 
            Box(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small).padding(12.dp)) {
                RichLine(element.text, MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onBackground), isOffline, posts, addendums, navController, onAddendumSelected, onPersonSelected)
            }
        }
        is ContentElement.Table -> {
            // Render table in a Card with header background, vertical separators and selectable rows
            var selectedRow by remember { mutableStateOf(-1) }
            Card(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { 
                Column(modifier = Modifier.fillMaxWidth()) {
                    val columnCount = element.header.size
                    // hide columns whose header is exactly "-"
                    var visibleIndices = (0 until columnCount).filter { idx ->
                        val h = element.header.getOrNull(idx)?.trim()
                        h != "-"
                    }
                    if (visibleIndices.isEmpty()) visibleIndices = (0 until columnCount).toList()

                    // Header with vertical separators
                    Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer)) {
                        for ((idxIndex, i) in visibleIndices.withIndex()) {
                            val cell = element.header.getOrNull(i) ?: ""
                            val cellParts = remember(cell, posts) { parseInlineParts(cell, posts) }
                            val linkColor = MaterialTheme.colorScheme.primary
                            val cellAnnotated = remember(cellParts, linkColor) { buildAnnotatedStringFromParts(cellParts, linkColor) }
                            Box(modifier = Modifier.weight(1f).padding(8.dp)) {
                                Text(text = cellAnnotated, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            if (idxIndex < visibleIndices.size - 1) Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
                        }
                    }
                    Divider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

                    // Rows (clickable/selectable)
                    element.rows.forEachIndexed { rowIdx, row ->
                        val isSelected = rowIdx == selectedRow
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { selectedRow = rowIdx }
                                .padding(vertical = 6.dp)
                        ) {
                            for ((idxIndex, i) in visibleIndices.withIndex()) {
                                val cell = row.getOrNull(i) ?: ""
                                Box(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                    RenderTableCell(cell = cell, isOffline = isOffline, posts = posts)
                                }
                                if (idxIndex < visibleIndices.size - 1) Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)))
                            }
                        }
                        if (rowIdx < element.rows.size - 1) Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), thickness = 0.5.dp)
                    }
                }
            }
        }
        is ContentElement.Image, is ContentElement.ImageWithMeta -> RenderImage(element, isOffline, posts, navController, showImagePaths)
        is ContentElement.VideoPlayer -> {
            if (isOffline) Text(text = "*[Video nedostupné v offline režimu]*", style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(vertical = 8.dp))
            else DisableSelection { 
                OutlinedButton(onClick = { navController.navigate(VideoPlayerRoute(videoUrl = Uri.encode(element.videoUrl))) }, modifier = Modifier.padding(vertical = 8.dp)) {
                    Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = "Přehrát video", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Video", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        is ContentElement.ClickableLink -> {
            val linkText = element.text.trim()
            if (linkText.isNotBlank()) {
                Text( 
                    text = linkText,
                    style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.primary, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                    modifier = Modifier.clickable {
                        if (element.postId != null) navController.navigate(com.tobiso.tobisoappnative.navigation.PostDetailRoute(element.postId))
                        else if (!isOffline) {
                            val url = element.url
                            val fullUrl = if (url.startsWith("http")) url else "https://files.tobiso.com/" + url.removePrefix("/")
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(fullUrl))
                            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            try { navController.context.startActivity(intent) } catch (e: Exception) { timber.log.Timber.e(e, "Chyba při otevírání odkazu") }
                        }
                    }
                )
            }
        }
        is ContentElement.AddendumReference -> {
            // handled inline
        }
        is ContentElement.Graph -> GraphView(element.source)
        is ContentElement.Flowchart -> FlowchartView(element.source)
        is ContentElement.Venn -> VennView(element.source)
        is ContentElement.Er -> com.tobiso.tobisoappnative.components.graph.ErView(element.source)
        is ContentElement.BoxDiagram -> BoxDiagramView(element)
        is ContentElement.Document -> {
            DisableSelection {
                OutlinedButton(
                    enabled = !isOffline,
                    onClick = {
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(element.url))
                        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        try { navController.context.startActivity(intent) } catch (e: Exception) { timber.log.Timber.e(e, "Chyba při otevírání dokumentu") }
                    },
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.FileDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(element.label.ifBlank { "Dokument" })
                }
            }
        }
    }
}

/** A line of markdown (numbered-list item, quote) rendered with inline formatting and links. */
@Composable
private fun RichLine(
    text: String,
    style: TextStyle,
    isOffline: Boolean,
    posts: List<Post>,
    addendums: List<Addendum>,
    navController: NavController,
    onAddendumSelected: (Addendum) -> Unit,
    onPersonSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val parts = remember(text, posts) { parseInlineParts(text, posts) }
    val annotated = remember(parts, linkColor) { buildAnnotatedStringFromParts(parts, linkColor) }
    val clickable = annotated.getStringAnnotations(0, annotated.length).isNotEmpty()
    if (!clickable) Text(text = annotated, style = style, modifier = modifier)
    else ClickableText(text = annotated, style = style, modifier = modifier, onClick = { offset ->
        handleAnnotatedClick(annotated, offset, parts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected)
    })
}

@Composable
private fun BoxDiagramView(element: ContentElement.BoxDiagram) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        element.roots.forEach { BoxNodeView(it) }
    }
}

@Composable
private fun BoxNodeView(node: BoxNode) {
    val lineColor = MaterialTheme.colorScheme.outline
    Column {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(node.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            if (!node.description.isNullOrBlank()) {
                Text(node.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f))
            }
        }
        if (node.children.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .padding(start = 14.dp, top = 6.dp)
                    .drawBehind { drawLine(lineColor, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(0f, size.height), 2.dp.toPx()) }
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                node.children.forEach { BoxNodeView(it) }
            }
        }
    }
}

@Composable
private fun RenderParagraph(
    element: ContentElement.Paragraph,
    isOffline: Boolean,
    posts: List<Post>,
    addendums: List<Addendum>,
    navController: NavController,
    onAddendumSelected: (Addendum) -> Unit,
    onPersonSelected: (String) -> Unit = {}
) {
    val linkColor = MaterialTheme.colorScheme.primary
    if (hasFraction(element.parts) || hasPersonMention(element.parts)) {
        RenderInlinePartsRow(
            parts = element.parts,
            style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
            linkColor = linkColor,
            modifier = Modifier.padding(bottom = 8.dp),
            isOffline = isOffline,
            posts = posts,
            navController = navController,
            onPersonSelected = onPersonSelected
        )
        return
    }
    val annotated = remember(element.parts, linkColor) { buildAnnotatedStringFromParts(element.parts, linkColor) }
    val text = annotated.text
    val addendumRanges = annotated.getStringAnnotations("ADDENDUM", 0, text.length)
    val hasClickable = addendumRanges.isNotEmpty() ||
        annotated.getStringAnnotations("URL", 0, text.length).isNotEmpty()
        if (addendumRanges.isEmpty()) {
            if (!hasClickable) Text(text = annotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(bottom = 8.dp))
            else ClickableText(text = annotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(bottom = 8.dp), onClick = { offset ->
                handleAnnotatedClick(annotated, offset, element.parts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected)
            })
    } else {
        Row(modifier = Modifier.padding(bottom = 8.dp)) {
            var lastIndex = 0
            for (range in addendumRanges) {
                val start = range.start
                val end = range.end
                if (lastIndex < start) {
                    val subAnnotated = annotated.subSequence(lastIndex, start)
                    val subHasClickable = subAnnotated.getStringAnnotations("URL", 0, subAnnotated.length).isNotEmpty() ||
                        subAnnotated.getStringAnnotations("PERSON", 0, subAnnotated.length).isNotEmpty()
                    if (!subHasClickable) Text(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.weight(1f))
                    else ClickableText(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), onClick = { offset -> handleAnnotatedClick(annotated, lastIndex + offset, element.parts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected) })
                }
                val addendumId = range.item.toIntOrNull()
                val addendum = addendums.find { it.id == addendumId }
                if (addendum != null) IconButton(onClick = { onAddendumSelected(addendum) }, modifier = Modifier.size(18.dp).padding(horizontal = 2.dp)) { Icon(imageVector = Icons.Rounded.Help, contentDescription = "Zobrazit dodatek", tint = MaterialTheme.colorScheme.primary) }
                lastIndex = end
            }
                if (lastIndex < text.length) {
                    val subAnnotated = annotated.subSequence(lastIndex, text.length)
                    val subHasClickable = subAnnotated.getStringAnnotations("URL", 0, subAnnotated.length).isNotEmpty() ||
                        subAnnotated.getStringAnnotations("PERSON", 0, subAnnotated.length).isNotEmpty()
                    if (!subHasClickable) Text(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground))
                    else ClickableText(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), onClick = { offset -> handleAnnotatedClick(annotated, lastIndex + offset, element.parts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected) })
                }
        }
    }
}

@Composable
private fun RenderInlineText(
    element: ContentElement.InlineText,
    isOffline: Boolean,
    posts: List<Post>,
    addendums: List<Addendum>,
    navController: NavController,
    onAddendumSelected: (Addendum) -> Unit,
    onPersonSelected: (String) -> Unit = {}
) {
    val linkColor = MaterialTheme.colorScheme.primary
    if (hasFraction(element.parts) || hasPersonMention(element.parts)) {
        RenderInlinePartsRow(
            parts = element.parts,
            style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
            linkColor = linkColor,
            isOffline = isOffline,
            posts = posts,
            navController = navController,
            onPersonSelected = onPersonSelected
        )
        return
    }
    val annotated = remember(element.parts, linkColor) { buildAnnotatedStringFromParts(element.parts, linkColor) }
    val text = annotated.text
    val addendumRanges = annotated.getStringAnnotations("ADDENDUM", 0, text.length)
    val hasClickable = addendumRanges.isNotEmpty() ||
        annotated.getStringAnnotations("URL", 0, text.length).isNotEmpty()
    if (addendumRanges.isEmpty()) {
        if (!hasClickable) Text(text = annotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground))
        else ClickableText(text = annotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), onClick = { offset -> handleAnnotatedClick(annotated, offset, element.parts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected) })
    } else {
        Row {
            var lastIndex = 0
            for (range in addendumRanges) {
                val start = range.start
                val end = range.end
                if (lastIndex < start) {
                    val subAnnotated = annotated.subSequence(lastIndex, start)
                    val subHasClickable = subAnnotated.getStringAnnotations("URL", 0, subAnnotated.length).isNotEmpty() ||
                        subAnnotated.getStringAnnotations("PERSON", 0, subAnnotated.length).isNotEmpty()
                    if (!subHasClickable) Text(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground))
                    else ClickableText(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), onClick = { offset -> handleAnnotatedClick(annotated, lastIndex + offset, element.parts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected) })
                }
                val addendumId = range.item.toIntOrNull()
                val addendum = addendums.find { it.id == addendumId }
                if (addendum != null) IconButton(onClick = { onAddendumSelected(addendum) }, modifier = Modifier.size(18.dp).padding(horizontal = 2.dp)) { Icon(imageVector = Icons.Rounded.Help, contentDescription = "Zobrazit dodatek", tint = MaterialTheme.colorScheme.primary) }
                lastIndex = end
            }
            if (lastIndex < text.length) {
                val subAnnotated = annotated.subSequence(lastIndex, text.length)
                ClickableText(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), onClick = { offset -> handleAnnotatedClick(annotated, lastIndex + offset, element.parts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected) })
            }
        }
    }
}

@Composable
private fun RenderBulletList(
    element: ContentElement.BulletList,
    isOffline: Boolean,
    posts: List<Post>,
    addendums: List<Addendum>,
    navController: NavController,
    onAddendumSelected: (Addendum) -> Unit,
    onPersonSelected: (String) -> Unit = {}
) {
    val indent = when (element.level) { 1 -> 16.dp; 2 -> 32.dp; 3 -> 48.dp; 4 -> 64.dp; else -> 16.dp }
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        element.items.forEach { itemParts ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.Top, modifier = Modifier.padding(start = indent)) {
                Text("•", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp, top = 2.dp))
                val linkColor = MaterialTheme.colorScheme.primary
                if (hasFraction(itemParts) || hasPersonMention(itemParts)) {
                    RenderInlinePartsRow(
                        parts = itemParts,
                        style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                        linkColor = linkColor,
                        modifier = Modifier.weight(1f),
                        isOffline = isOffline,
                        posts = posts,
                        navController = navController,
                        onPersonSelected = onPersonSelected
                    )
                } else {
                    val annotated = remember(itemParts, linkColor) { buildAnnotatedStringFromParts(itemParts, linkColor) }
                    val text = annotated.text
                    val addendumRanges = annotated.getStringAnnotations("ADDENDUM", 0, text.length)
                    val hasClickable = addendumRanges.isNotEmpty() ||
                        annotated.getStringAnnotations("URL", 0, text.length).isNotEmpty()
                    if (addendumRanges.isEmpty()) {
                        if (!hasClickable) Text(text = annotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.weight(1f))
                        else ClickableText(text = annotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.weight(1f), onClick = { offset -> handleAnnotatedClick(annotated, offset, itemParts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected) })
                    } else {
                        Row(modifier = Modifier.weight(1f)) {
                            var lastIndex = 0
                            for (range in addendumRanges) {
                                val start = range.start; val end = range.end
                                if (lastIndex < start) {
                                    val subAnnotated = annotated.subSequence(lastIndex, start)
                                    val subHasClickable = subAnnotated.getStringAnnotations("URL", 0, subAnnotated.length).isNotEmpty()
                                    if (!subHasClickable) Text(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground))
                                    else ClickableText(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), onClick = { offset -> handleAnnotatedClick(annotated, lastIndex + offset, itemParts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected) })
                                }
                                val addendumId = range.item.toIntOrNull()
                                val addendum = addendums.find { it.id == addendumId }
                                if (addendum != null) IconButton(onClick = { onAddendumSelected(addendum) }, modifier = Modifier.size(18.dp).padding(horizontal = 2.dp)) { Icon(imageVector = Icons.Rounded.Help, contentDescription = "Zobrazit dodatek", tint = MaterialTheme.colorScheme.primary) }
                                lastIndex = end
                            }
                            if (lastIndex < text.length) {
                                val subAnnotated = annotated.subSequence(lastIndex, text.length)
                                ClickableText(text = subAnnotated, style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground), onClick = { offset -> handleAnnotatedClick(annotated, lastIndex + offset, itemParts, posts, isOffline, navController, addendums, onAddendumSelected, onPersonSelected) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderImage(
    element: ContentElement,
    isOffline: Boolean,
    posts: List<Post>,
    navController: NavController,
    showImagePaths: Boolean
) {
    val alt: String; val url: String; var caption: String? = null; var source: String? = null; var isTobiso = false
    if (element is ContentElement.Image) { alt = element.alt; url = element.url }
    else { val meta = element as ContentElement.ImageWithMeta; alt = meta.alt; url = meta.url; caption = meta.caption; source = meta.source; isTobiso = meta.isTobiso }

    val originalUrl = url
    val baseAppliedUrl = if (originalUrl.startsWith("http")) originalUrl else "https://files.tobiso.com/" + originalUrl.removePrefix("/")
    val isBlockedByOffline = isOffline && baseAppliedUrl.contains("images/")
    val finalUrlForImage = if (isBlockedByOffline) null else baseAppliedUrl

    if (finalUrlForImage != null) {
        var showLightbox by remember { mutableStateOf(false) }
        if (showLightbox) {
            ImageLightbox(model = finalUrlForImage, contentDescription = alt, caption = caption, source = source, onDismiss = { showLightbox = false })
        }
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            LoadingAsyncImage(model = finalUrlForImage, contentDescription = alt, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 400.dp).padding(vertical = 6.dp).clickable { showLightbox = true })
            if (!caption.isNullOrBlank() || !source.isNullOrBlank()) {
                DisableSelection {
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            if (!caption.isNullOrBlank()) Text(text = caption, style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onBackground))
                            if (!source.isNullOrBlank()) {
                                val sourceParts = remember(source) { parseInlineParts(linkifyBareUrls(source), posts) }
                                val linkColor = MaterialTheme.colorScheme.primary
                                val sourceAnnotated = remember(sourceParts, linkColor) { buildAnnotatedStringFromParts(sourceParts, linkColor) }
                                val sourceUrlAnnotations = sourceAnnotated.getStringAnnotations("URL", 0, sourceAnnotated.length)
                                if (sourceUrlAnnotations.isEmpty()) Text(text = sourceAnnotated, style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(top = 6.dp))
                                else ClickableText(text = sourceAnnotated, style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(top = 6.dp), onClick = { offset ->
                                    sourceAnnotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { ann ->
                                        val url = ann.item
                                        val linkPart = sourceParts.filterIsInstance<InlinePart.Link>().find { it.url == url }
                                        if (linkPart?.postId != null) navController.navigate(com.tobiso.tobisoappnative.navigation.PostDetailRoute(linkPart.postId))
                                        else if (!isOffline) {
                                            val fullUrl = if (url.startsWith("http")) url else "https://files.tobiso.com/" + url.removePrefix("/")
                                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(fullUrl))
                                            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            try { navController.context.startActivity(intent) } catch (e: Exception) { timber.log.Timber.e(e, "Chyba při otevírání zdrojového odkazu") }
                                        }
                                    }
                                })
                            }
                        }
                    }
                }
            }
            if (showImagePaths) {
                Text(text = "Original: $originalUrl", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(start = 4.dp))
                Text(text = "Used: $baseAppliedUrl", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(start = 4.dp))
                Text(text = "Offline blocked: $isBlockedByOffline", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(start = 4.dp))
            }
        }
    } else {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Text("[Obrázek: $alt - nedostupný v offline režimu]", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground))
            if (showImagePaths) {
                Text(text = "Original: $originalUrl", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(start = 4.dp))
                Text(text = "Used: $baseAppliedUrl", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(start = 4.dp))
                Text(text = "Offline blocked: $isBlockedByOffline", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground), modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

private val bareUrlRegex = Regex("""(?<!\]\()(?<![\w/])https?://[^\s)\]]+[^\s)\].,;:!?]""")

/** Wraps bare http(s) URLs in markdown link syntax so they render as clickable links. */
private fun linkifyBareUrls(text: String): String =
    if (text.contains("](")) text else bareUrlRegex.replace(text) { "[${it.value}](${it.value})" }

private val tableCellImageRegex = Regex("""^!\[([^\]]*)\]\(([^)]+)\)$""")

@Composable
private fun RenderTableCell(cell: String, isOffline: Boolean, posts: List<Post>) {
    val imageMatch = remember(cell) { tableCellImageRegex.matchEntire(cell.trim()) }
    if (imageMatch != null) {
        val alt = imageMatch.groupValues[1]
        val url = imageMatch.groupValues[2]
        val resolvedUrl = if (url.startsWith("http")) url else "https://files.tobiso.com/" + url.removePrefix("/")
        val isBlocked = isOffline && resolvedUrl.contains("images/")
        if (isBlocked) {
            Text(text = "[${alt.ifBlank { "obrázek" }}]", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground))
        } else {
            var showLightbox by remember { mutableStateOf(false) }
            if (showLightbox) {
                ImageLightbox(model = resolvedUrl, contentDescription = alt, caption = alt.takeIf { it.isNotBlank() }, source = null, onDismiss = { showLightbox = false })
            }
            LoadingAsyncImage(
                model = resolvedUrl,
                contentDescription = alt,
                modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp).clickable { showLightbox = true }
            )
        }
    } else {
        val parts = remember(cell, posts) { parseInlineParts(cell, posts) }
        val linkColor = MaterialTheme.colorScheme.primary
        val annotated = remember(parts, linkColor) { buildAnnotatedStringFromParts(parts, linkColor) }
        Text(text = annotated, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun handleAnnotatedClick(
    annotated: AnnotatedString,
    offset: Int,
    parts: List<InlinePart>,
    posts: List<Post>,
    isOffline: Boolean,
    navController: NavController,
    addendums: List<Addendum>,
    onAddendumSelected: (Addendum) -> Unit,
    onPersonSelected: (String) -> Unit = {}
) {
    annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { ann ->
        val url = ann.item
        val linkPart = parts.filterIsInstance<InlinePart.Link>().find { it.url == url }
        if (linkPart != null) {
            if (linkPart.postId != null) navController.navigate(com.tobiso.tobisoappnative.navigation.PostDetailRoute(linkPart.postId))
            else if (!isOffline && linkPart.url.startsWith("http")) {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(linkPart.url))
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                try { navController.context.startActivity(intent) } catch (e: Exception) { timber.log.Timber.e(e, "Chyba při otevírání odkazu") }
            }
        }
    }
    annotated.getStringAnnotations("ADDENDUM", offset, offset).firstOrNull()?.let { ann ->
        val addendumId = ann.item.toIntOrNull()
        if (addendumId != null) {
            val addendum = addendums.find { it.id == addendumId }
            if (addendum != null) onAddendumSelected(addendum)
        }
    }
    annotated.getStringAnnotations("PERSON", offset, offset).firstOrNull()?.let { ann ->
        onPersonSelected(ann.item)
    }
}

private sealed class InlineSegment {
    data class TextGroup(val parts: List<InlinePart>) : InlineSegment()
    data class FractionItem(val fraction: InlinePart.Fraction) : InlineSegment()
    data class PersonItem(val canonicalName: String, val displayText: String) : InlineSegment()
}

private fun segmentParts(parts: List<InlinePart>): List<InlineSegment> {
    val result = mutableListOf<InlineSegment>()
    var buffer = mutableListOf<InlinePart>()
    for (part in parts) {
        when (part) {
            is InlinePart.Fraction -> {
                if (buffer.isNotEmpty()) { result.add(InlineSegment.TextGroup(buffer.toList())); buffer = mutableListOf() }
                result.add(InlineSegment.FractionItem(part))
            }
            is InlinePart.PersonMention -> {
                if (buffer.isNotEmpty()) { result.add(InlineSegment.TextGroup(buffer.toList())); buffer = mutableListOf() }
                result.add(InlineSegment.PersonItem(part.canonicalName, part.name))
            }
            else -> buffer.add(part)
        }
    }
    if (buffer.isNotEmpty()) result.add(InlineSegment.TextGroup(buffer.toList()))
    return result
}

private fun hasFraction(parts: List<InlinePart>) = parts.any { it is InlinePart.Fraction }
private fun hasPersonMention(parts: List<InlinePart>) = parts.any { it is InlinePart.PersonMention }

/**
 * Text with the article inline syntax (fractions, <sub>/<sup>, bold...) for questions and answers.
 * Plain strings take the cheap path through a regular Text.
 */
@Composable
fun RichInlineText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified
) {
    val resolved = if (color == Color.Unspecified) style else style.copy(color = color)
    if (text.none { it == '<' || it == '{' || it == '/' }) {
        Text(text, style = resolved, modifier = modifier)
        return
    }
    val parts = remember(text) { parseInlineParts(text) }
    if (hasFraction(parts)) {
        RenderInlinePartsRow(parts = parts, style = resolved, linkColor = Color.Unspecified, modifier = modifier)
    } else {
        val annotated = remember(parts) { buildAnnotatedStringFromParts(parts) }
        Text(annotated, style = resolved, modifier = modifier)
    }
}

@Composable
private fun RenderInlinePartsRow(
    parts: List<InlinePart>,
    style: TextStyle,
    linkColor: Color,
    modifier: Modifier = Modifier,
    isOffline: Boolean = false,
    posts: List<Post> = emptyList(),
    navController: NavController? = null,
    onPersonSelected: (String) -> Unit = {}
) {
    val segments = remember(parts) { segmentParts(parts) }
    FlowRow(itemVerticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = modifier) {
        segments.forEach { segment ->
            when (segment) {
                is InlineSegment.TextGroup -> {
                    val annotated = remember(segment.parts, linkColor) { buildAnnotatedStringFromParts(segment.parts, linkColor) }
                    val hasClickable = annotated.getStringAnnotations("URL", 0, annotated.length).isNotEmpty()
                    if (!hasClickable || navController == null) {
                        Text(text = annotated, style = style)
                    } else {
                        ClickableText(text = annotated, style = style, onClick = { offset ->
                            annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { ann ->
                                val url = ann.item
                                val linkPart = segment.parts.filterIsInstance<InlinePart.Link>().find { it.url == url }
                                if (linkPart?.postId != null) navController.navigate(com.tobiso.tobisoappnative.navigation.PostDetailRoute(linkPart.postId))
                                else if (!isOffline && url.startsWith("http")) {
                                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    try { navController.context.startActivity(intent) } catch (_: Exception) {}
                                }
                            }
                        })
                    }
                }
                is InlineSegment.FractionItem -> {
                    val numAnnotated = remember(segment.fraction.numerator, linkColor) { buildAnnotatedStringFromParts(segment.fraction.numerator, linkColor) }
                    val denAnnotated = remember(segment.fraction.denominator, linkColor) { buildAnnotatedStringFromParts(segment.fraction.denominator, linkColor) }
                    InlineFraction(numerator = numAnnotated, denominator = denAnnotated)
                }
                is InlineSegment.PersonItem -> {
                    Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        modifier = Modifier.clickable { onPersonSelected(segment.canonicalName) }
                    ) {
                        Text(
                            text = segment.displayText,
                            style = style.copy(
                                color = linkColor,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.None,
                                fontStyle = FontStyle.Normal
                            )
                        )
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = linkColor,
                            modifier = Modifier.size(14.dp).padding(start = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

fun buildAnnotatedStringFromParts(parts: List<InlinePart>, linkColor: Color = Color.Unspecified): AnnotatedString {
    return buildAnnotatedString {
        for (part in parts) {
            when (part) {
                is InlinePart.Text -> append(part.text)
                is InlinePart.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part.text) }
                is InlinePart.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(part.text) }
                is InlinePart.BoldItalic -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) { append(part.text) }
                is InlinePart.Link -> {
                    val start = length
                    val linkStyle = if (linkColor != Color.Unspecified) SpanStyle(color = linkColor, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline) else SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
                    append(part.text)
                    addStyle(linkStyle, start, start + part.text.length)
                    addStringAnnotation("URL", part.url, start, start + part.text.length)
                }
                is InlinePart.Addendum -> {
                    val start = length
                    append("\uFFFC")
                    addStringAnnotation("ADDENDUM", part.addendumId.toString(), start, start + 1)
                }
                is InlinePart.Strikethrough -> {
                    val start = length
                    val inner = buildAnnotatedStringFromParts(part.parts, linkColor)
                    append(inner)
                    addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, start + inner.length)
                }
                is InlinePart.Subscript -> withStyle(SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = 0.75f.em)) { append(part.text) }
                is InlinePart.Superscript -> withStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.75f.em)) { append(part.text) }
                is InlinePart.Fraction -> {
                    // Fallback for contexts that can't render composables (e.g. table cells).
                    // Proper visual rendering happens via RenderInlinePartsRow.
                    append(buildAnnotatedStringFromParts(part.numerator, linkColor))
                    append("/")
                    append(buildAnnotatedStringFromParts(part.denominator, linkColor))
                }
                is InlinePart.Code -> withStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.9f.em, background = linkColor.takeIf { it != Color.Unspecified }?.copy(alpha = 0.12f) ?: Color.Unspecified)
                ) { append(part.text) }
                is InlinePart.PersonMention -> {
                    val start = length
                    withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Bold)) { append(part.name) }
                    addStringAnnotation("PERSON", part.canonicalName, start, start + part.name.length)
                }
            }
        }
    }
}
