package com.mojoxanadu.todolist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mojoxanadu.todolist.model.TodoItem
import com.mojoxanadu.todolist.data.TodoTreeOps
import com.mojoxanadu.todolist.ui.VaultState
import com.mojoxanadu.todolist.ui.VaultViewModel

class MainActivity : ComponentActivity() {
    private val vm: VaultViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = dynamicLightOrFallback()) {
                AppRoot(vm)
            }
        }
    }
}

@Composable
private fun dynamicLightOrFallback(): ColorScheme = lightColorScheme()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(vm: VaultViewModel) {
    val state by vm.state.collectAsState()
    val syncing by vm.syncing.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Todo List") },
                actions = {
                    if (syncing) CircularProgressIndicator(
                        modifier = Modifier.padding(end = 12.dp).size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    if (state is VaultState.Ready) {
                        IconButton(onClick = { vm.lock() }) {
                            Icon(Icons.Default.Lock, contentDescription = "Lock")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (state is VaultState.Ready) {
                FloatingActionButton(onClick = { vm.addRoot("") }) {
                    Icon(Icons.Default.Add, contentDescription = "Add item")
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (val s = state) {
                is VaultState.NeedsConfig -> ConfigScreen(onSave = vm::saveConfig)
                is VaultState.Locked -> UnlockScreen(onUnlock = vm::unlock)
                is VaultState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(s.msg)
                    }
                }
                is VaultState.Error -> ErrorScreen(s.msg, onRetry = { vm.lock() })
                is VaultState.Ready -> TodoScreen(s, vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigScreen(onSave: (String, String, String) -> Unit) {
    var token by rememberSaveable { mutableStateOf("") }
    var owner by rememberSaveable { mutableStateOf("mojoxanadu") }
    var repo  by rememberSaveable { mutableStateOf("todo") }
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("First-time setup", style = MaterialTheme.typography.headlineSmall)
        Text("Your password never leaves this device.", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(token, { token = it }, label = { Text("GitHub token") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(owner, { owner = it }, label = { Text("Owner") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(repo,  { repo = it }, label = { Text("Repo") },  modifier = Modifier.fillMaxWidth())
        Button(onClick = { onSave(token.trim(), owner.trim(), repo.trim()) }, enabled = token.isNotBlank() && owner.isNotBlank() && repo.isNotBlank()) {
            Text("Save")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnlockScreen(onUnlock: (String) -> Unit) {
    var pw by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Lock, contentDescription = null)
        Spacer(Modifier.height(12.dp))
        Text("Unlock vault", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            pw, { pw = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onUnlock(pw) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onUnlock(pw) }, enabled = pw.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Text("Unlock")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "If this repo has no vault yet, it'll be created with this password.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ErrorScreen(msg: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Warning, contentDescription = null)
        Spacer(Modifier.height(12.dp))
        Text(msg, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) { Text("Back") }
    }
}

@Composable
private fun TodoScreen(state: VaultState.Ready, vm: VaultViewModel) {
    val rows = remember(state.list) { TodoTreeOps.flatten(state.list.items) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        items(rows, key = { it.item.id }) { row ->
            TodoRow(
                row = row,
                onTextChange = { vm.setText(row.item, it) },
                onToggle = { vm.toggle(row.item) },
                onDelete = { vm.delete(row.item) },
                onIndent = { vm.indent(row.item) },
                onUnindent = { vm.unindent(row.item) },
            )
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoRow(
    row: TodoTreeOps.FlatRow,
    onTextChange: (String) -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onIndent: () -> Unit,
    onUnindent: () -> Unit,
) {
    val item = row.item
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = (row.depth * 24).dp, end = 0.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.checked, onCheckedChange = { onToggle() })
        var local by remember(item.id) { mutableStateOf(item.text) }
        // Keep model in sync only when local changes; debounce happens at ViewModel level.
        LaunchedEffect(local) { if (local != item.text) onTextChange(local) }
        OutlinedTextField(
            value = local,
            onValueChange = { local = it },
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text("Item") },
        )
        IconButton(onClick = onUnindent) {
            Icon(Icons.AutoMirrored.Filled.FormatIndentDecrease, contentDescription = "Unindent")
        }
        IconButton(onClick = onIndent) {
            Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, contentDescription = "Indent")
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete")
        }
    }
}
