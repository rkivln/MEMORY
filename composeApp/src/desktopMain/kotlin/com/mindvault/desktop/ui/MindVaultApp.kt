package com.mindvault.desktop.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mindvault.desktop.AppContainer
import com.mindvault.desktop.data.KnowledgeKind

@Composable internal fun MindVaultApp() {
    var dark by remember { mutableStateOf(false) }
    val vm = remember { VaultViewModel(AppContainer.vault) }
    MindVaultTheme(dark) {
        Row(Modifier.fillMaxSize()) {
            NavigationRail { NavigationRailItem(true, { vm.newNote() }, { Text("Notes") }); NavigationRailItem(false, { vm.newNote(KnowledgeKind.CAPTURE) }, { Text("Capture") }); Spacer(Modifier.weight(1f)); NavigationRailItem(false, { dark = !dark }, { Text("Theme") }) }
            VerticalDivider()
            Column(Modifier.width(320.dp).fillMaxHeight().padding(16.dp)) { Text("All Knowledge", style = MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(12.dp)); vm.notes.forEach { note -> ListItem({ Text(note.title) }, modifier = Modifier.fillMaxWidth()) }; Button({ vm.newNote() }) { Text("New note") } }
            VerticalDivider()
            Column(Modifier.fillMaxSize().padding(32.dp)) { OutlinedTextField(vm.title, vm::editTitle, Modifier.fillMaxWidth(), placeholder = { Text("Untitled note") }); Spacer(Modifier.height(8.dp)); OutlinedTextField(vm.tags, vm::editTags, Modifier.fillMaxWidth(), placeholder = { Text("Tags") }); Row { listOf("# " to "H1", "**" to "Bold", "- " to "List", "> " to "Quote", "```\n" to "Code").forEach { (markdown,label) -> TextButton({ vm.insertMarkdown(markdown, if (markdown == "**") "**" else "") }) { Text(label) } } }; OutlinedTextField(vm.content, vm::editContent, Modifier.fillMaxWidth().weight(1f), placeholder = { Text("Write…") }); Text("${vm.content.trim().split(' ', '\n', '\t').filter { it.isNotBlank() }.size} words · ${vm.content.length} characters"); Button({ vm.saveNow() }) { Text("Save") } }
        }
    }
}
