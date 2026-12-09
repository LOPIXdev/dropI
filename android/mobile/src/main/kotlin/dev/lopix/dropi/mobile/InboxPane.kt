package dev.lopix.dropi.mobile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.lopix.dropi.core.CaptureRecord
import dev.lopix.dropi.core.InputType
import java.util.UUID

@Composable
internal fun InboxPane(
    workspace: MobileWorkspace,
    selected: UUID?,
    select: (UUID?) -> Unit,
    onConnect: () -> Unit,
    copy: (String) -> Unit,
) {
    val records = workspace.records
    val record = records?.firstOrNull { it.id == selected }
    if (record != null) {
        DropDetail(workspace, record, onBack = { select(null) }, copy)
        return
    }
    val sessions = remember(records) { inboxSessions(records.orEmpty()) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SectionTitle("Your drops") }
        if (workspace.url == null) {
            if (!workspace.busy) item { Button(onClick = onConnect) { Text("Set up a connection") } }
        } else {
            item { OutlinedButton(onClick = workspace::refreshInbox, enabled = !workspace.busy) { Text("Refresh inbox") } }
            workspace.inboxError?.let { error -> item { StatusText(error, error = true) } }
            if (records == null && workspace.busy) item { StatusText("Loading inbox…") }
            if (workspace.pending.isNotEmpty()) item { PendingDrops(workspace, copy) }
            if (records?.isEmpty() == true) item { Text("No synced drops yet.") }
        }
        var previousDay: java.time.LocalDate? = null
        sessions.forEach { session ->
            val first = session.first()
            val heading = dayHeading(first.capturedAt)
            if (heading.key != previousDay) {
                previousDay = heading.key
                item(key = "day-${heading.key}") {
                    Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(heading.title, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                            style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(heading.detail.uppercase(), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 5.dp))
                    }
                }
            }
            if (session.size > 1) item(key = "session-${first.id}") {
                Text("${clockTime(session.last().capturedAt)}–${clockTime(first.capturedAt)} · ${session.size} drops",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(session, key = { it.id.toString() }) { drop ->
                Column(Modifier.fillMaxWidth().clickable { workspace.clearInboxError(); select(drop.id) }.padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(clockTime(drop.capturedAt), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        Text("${drop.source.label()} · ${if (drop.inputType == InputType.VOICE) "Voice" else "Text"}",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        StatusChip("Synced", synced = true)
                    }
                    Text(drop.text, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 27.sp),
                        maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DropDetail(workspace: MobileWorkspace, record: CaptureRecord, onBack: () -> Unit, copy: (String) -> Unit) {
    val edit = workspace.edit?.takeIf { it.id == record.id }
    var confirmDelete by remember(record.id) { mutableStateOf(false) }
    var copied by remember(record.id) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("Back to inbox") }
        SectionTitle("Review drop")
        DropPanel {
            RecordMetadata(record)
            if (edit == null) {
                DropText("Display text", record.text)
            } else {
                OutlinedTextField(edit.text, workspace::changeEdit, Modifier.fillMaxWidth(),
                    enabled = !workspace.busy, label = { Text("Display text") }, minLines = 3, maxLines = 8,
                    isError = !validText(edit.text),
                    supportingText = if (!validText(edit.text)) ({ Text("Enter 1–10,000 characters with some text.") }) else null)
            }
            DropText("Original text", record.rawText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (edit == null) {
                    OutlinedButton(onClick = { workspace.startEdit(record) }, enabled = !workspace.busy) { Text("Edit") }
                    TextButton(onClick = { copy(record.text); copied = "Display text copied." }) { Text("Copy") }
                    TextButton(onClick = { copy(record.rawText); copied = "Original text copied." }) { Text("Copy original") }
                    TextButton(onClick = { confirmDelete = true }, enabled = !workspace.busy) { Text("Delete") }
                } else {
                    Button(onClick = { workspace.saveEdit(record) }, enabled = !workspace.busy && validText(edit.text)) {
                        Text("Save edit")
                    }
                    TextButton(onClick = workspace::cancelEdit, enabled = !workspace.busy) { Text("Cancel edit") }
                }
            }
            copied?.let { StatusText(it) }
            workspace.inboxError?.let { StatusText(it, error = true) }
        }
    }
    if (confirmDelete) {
        ConfirmAction("Delete this drop?", "This removes the drop from the shared inbox.", "Delete drop", {
            confirmDelete = false
        }, {
            confirmDelete = false
            workspace.deleteRecord(record, onBack)
        })
    }
}

@Composable
private fun RecordMetadata(record: CaptureRecord) {
    val input = if (record.inputType == InputType.VOICE) "Voice" else "Text"
    Text("${record.source.label()} · $input · ${displayTime(record.capturedAt)}",
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
