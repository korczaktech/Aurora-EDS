package br.com.korczaktech.auroraeds.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.korczaktech.auroraeds.compiler.NativeNebula
import br.com.korczaktech.auroraeds.editor.NebulaLanguage
import br.com.korczaktech.auroraeds.files.ProjectFiles
import br.com.korczaktech.auroraeds.updates.ReleaseInfo
import br.com.korczaktech.auroraeds.updates.ReleaseUpdater
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuroraApp() {
    val context = LocalContext.current
    val files = remember { ProjectFiles(context) }
    val updater = remember { ReleaseUpdater(context) }
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf<File?>(null) }
    var value by remember {
        mutableStateOf(
            TextFieldValue(
                "funcao principal(): {\n    exibir(\"Aurora EDS\");\n};"
            )
        )
    }
    var entries by remember { mutableStateOf(files.list()) }
    var page by remember { mutableStateOf("editor") }
    var create by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("principal.nbx") }
    var status by remember { mutableStateOf("Pronto") }
    var terminalOutput by remember { mutableStateOf("Terminal Nebula pronto.\n") }
    var running by remember { mutableStateOf(false) }
    var releaseInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var updateStatus by remember { mutableStateOf("Verificando atualizações...") }
    var updateBusy by remember { mutableStateOf(false) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }

    fun execute(command: String) {
        if (running) return
        val target = runCatching {
            current?.let { files.save(it, value.text) } ?: files.save("principal.nbx", value.text)
        }.getOrElse {
            status = it.message ?: "Não foi possível salvar o arquivo."
            return
        }
        current = target
        entries = files.list()

        val args = when (command) {
            "emit-c" -> {
                val generated = File(files.rootDirectory(), "generated/" + target.nameWithoutExtension + ".c")
                generated.parentFile?.mkdirs()
                listOf("emit-c", target.absolutePath, "-o", generated.absolutePath)
            }
            else -> listOf(command, target.absolutePath)
        }
        terminalOutput = "$ nebula " + args.joinToString(" ") + "\nExecutando...\n"
        page = "terminal"
        running = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                NativeNebula.execute(context, args)
            }
            terminalOutput = terminalOutput.removeSuffix("Executando...\n") +
                result.output +
                "\n[ código de saída: " + result.exitCode + " ]"
            status = if (result.succeeded) "Comando concluído." else "Comando terminou com erro."
            running = false
        }
    }


    fun checkForUpdates() {
        if (updateBusy) return
        updateBusy = true
        updateStatus = "Consultando GitHub Releases..."
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { updater.fetchLatestRelease() } }
                .onSuccess { release ->
                    releaseInfo = release
                    updateStatus = if (release.isNewer) {
                        "Versão ${release.tag} disponível."
                    } else {
                        "Aurora EDS já está atualizado."
                    }
                    downloadedApk = null
                }
                .onFailure { updateStatus = it.message ?: "Falha ao consultar atualizações." }
            updateBusy = false
        }
    }

    fun downloadUpdate() {
        val release = releaseInfo ?: return
        if (updateBusy) return
        updateBusy = true
        updateStatus = "Baixando e verificando APK..."
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { updater.downloadAndVerify(release) } }
                .onSuccess {
                    downloadedApk = it
                    updateStatus = "APK verificado. A instalação pode ser iniciada."
                }
                .onFailure { updateStatus = it.message ?: "Falha ao baixar atualização." }
            updateBusy = false
        }
    }

    LaunchedEffect(Unit) { checkForUpdates() }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Falha ao ler.")
            val importedName = (uri.lastPathSegment?.substringAfterLast('/') ?: "importado")
                .substringAfterLast(':')
                .let { if (it.endsWith(".nbx")) it else "$it.nbx" }
            val file = files.save(importedName, text)
            current = file
            value = TextFieldValue(text)
            entries = files.list()
            page = "editor"
            status = "Importado: " + file.name
        }.onFailure { status = it.message ?: "Falha na importação." }
    }
    val projectImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)?.use { files.importProject(it) }
                ?: error("Falha ao abrir projeto ZIP.")
            entries = files.list()
            status = "Projeto importado."
        }.onFailure { status = it.message ?: "Falha na importação do projeto." }
    }
    val projectExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { files.exportProject(it) }
                ?: error("Falha ao criar projeto ZIP.")
            status = "Projeto exportado."
        }.onFailure { status = it.message ?: "Falha na exportação do projeto." }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(value.text) }
                ?: error("Falha ao exportar.")
            status = "Arquivo exportado."
        }.onFailure { status = it.message ?: "Falha na exportação." }
    }

    val prefix = value.text.take(value.selection.start)
        .substringAfterLast(' ')
        .substringAfterLast('\n')
        .takeWhile { it.isLetterOrDigit() || it == '_' }
    val suggestions = if (prefix.length >= 2) NebulaLanguage.suggestions(prefix) else emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Aurora EDS")
                        Text(current?.name ?: "Projeto Nebula", style = MaterialTheme.typography.labelSmall)
                    }
                },
                actions = {
                    IconButton(onClick = { create = true }) { Icon(Icons.Default.Add, "Novo") }
                    IconButton(onClick = {
                        val file = current?.let { files.save(it, value.text) } ?: files.save("principal.nbx", value.text)
                        current = file
                        entries = files.list()
                        status = "Salvo: " + file.name
                    }) { Icon(Icons.Default.Save, "Salvar") }
                    IconButton(onClick = { importer.launch(arrayOf("text/*", "application/octet-stream")) }) {
                        Icon(Icons.Default.FileOpen, "Importar")
                    }
                    IconButton(onClick = { exporter.launch(current?.name ?: "principal.nbx") }) {
                        Icon(Icons.Default.IosShare, "Exportar")
                    }
                    IconButton(onClick = { page = "files"; entries = files.list() }) {
                        Icon(Icons.Default.FolderOpen, "Arquivos")
                    }
                    IconButton(onClick = { page = "updates" }) {
                        Icon(Icons.Default.SystemUpdate, "Atualizações")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = page == "editor",
                    onClick = { page = "editor" },
                    icon = { Text("N") },
                    label = { Text("Editor") }
                )
                NavigationBarItem(
                    selected = page == "files",
                    onClick = { page = "files"; entries = files.list() },
                    icon = { Text("▤") },
                    label = { Text("Arquivos") }
                )
                NavigationBarItem(
                    selected = page == "diagnostics",
                    onClick = { page = "diagnostics" },
                    icon = { Text("!") },
                    label = { Text("Erros") }
                )
                NavigationBarItem(
                    selected = page == "terminal",
                    onClick = { page = "terminal" },
                    icon = { Text(">_") },
                    label = { Text("Terminal") }
                )
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            when (page) {
                "editor" -> {
                    Text("EDITOR · NBX", color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    BasicTextField(
                        value = value,
                        onValueChange = { value = it },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        textStyle = TextStyle(
                            color = Color(0xFFE8E8EF),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        ),
                        visualTransformation = Highlight,
                        decorationBox = { inner ->
                            Row(Modifier.fillMaxSize()) {
                                Column {
                                    repeat(value.text.count { it == '\n' } + 1) {
                                        Text(
                                            (it + 1).toString().padStart(2, ' '),
                                            color = Color.Gray,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(end = 12.dp)
                                        )
                                    }
                                }
                                Box(Modifier.fillMaxSize()) { inner() }
                            }
                        }
                    )
                    if (suggestions.isNotEmpty()) {
                        Text("SUGESTÕES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Row {
                            suggestions.take(4).forEach { word ->
                                TextButton(onClick = {
                                    val before = value.text.take(value.selection.start).dropLast(prefix.length)
                                    val after = value.text.drop(value.selection.start)
                                    val insertion = NebulaLanguage.snippet(word) ?: word
                                    val updated = before + insertion + after
                                    value = TextFieldValue(
                                        updated,
                                        androidx.compose.ui.text.TextRange(before.length + insertion.length)
                                    )
                                }) { Text(word) }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = !running, onClick = { execute("check") }) { Text("Verificar") }
                        TextButton(enabled = !running, onClick = { execute("run") }) { Text("Executar") }
                        TextButton(enabled = !running, onClick = { execute("emit-c") }) { Text("Gerar C") }
                    }
                    Text(status, style = MaterialTheme.typography.labelSmall)
                }
                "files" -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("ARQUIVOS .NBX")
                        TextButton(onClick = { create = true }) { Text("Novo") }
                    }
                    Row {
                        TextButton(onClick = { projectImporter.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                            Text("Importar ZIP")
                        }
                        TextButton(onClick = { projectExporter.launch("aurora-projeto.zip") }) {
                            Text("Exportar ZIP")
                        }
                    }
                    LazyColumn(Modifier.weight(1f)) {
                        items(entries) { file ->
                            ListItem(
                                headlineContent = { Text(file.name) },
                                supportingContent = { Text(file.relativeTo(files.rootDirectory()).path) },
                                trailingContent = {
                                    TextButton(onClick = {
                                        value = TextFieldValue(files.read(file))
                                        current = file
                                        page = "editor"
                                        status = "Aberto: " + file.name
                                    }) { Text("Abrir") }
                                }
                            )
                        }
                    }
                    if (entries.isEmpty()) Text("Nenhum arquivo criado.")
                }
                "updates" -> {
                    Text("ATUALIZAÇÕES", color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(updateStatus)
                    releaseInfo?.let { release ->
                        Spacer(Modifier.height(8.dp))
                        Text(release.name, style = MaterialTheme.typography.titleMedium)
                        Text("Tag: ${release.tag}", style = MaterialTheme.typography.labelMedium)
                        if (release.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            SelectionContainer { Text(release.notes, fontSize = 12.sp) }
                        }
                        if (release.isNewer) {
                            Button(
                                onClick = { downloadUpdate() },
                                enabled = !updateBusy && downloadedApk == null,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (downloadedApk == null) "Baixar e verificar APK" else "APK verificado") }
                        }
                    }
                    downloadedApk?.let { apk ->
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                runCatching { updater.openInstaller(apk) }
                                    .onSuccess { started ->
                                        updateStatus = if (started) "Instalador do Android aberto. Confirme a atualização no sistema."
                                            else "Autorize Aurora EDS a instalar apps desconhecidos e toque em Instalar novamente."
                                    }
                                    .onFailure { updateStatus = it.message ?: "Não foi possível abrir o instalador." }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (updater.canInstallPackages()) "Instalar atualização" else "Autorizar instalação") }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { checkForUpdates() }, enabled = !updateBusy, modifier = Modifier.fillMaxWidth()) {
                        Text("Verificar novamente")
                    }
                    if (updateBusy) CircularProgressIndicator(modifier = Modifier.padding(8.dp))
                    Text("As atualizações são obtidas exclusivamente das GitHub Releases oficiais. O APK só é liberado após conferir SHA-256, pacote, versão e certificado de assinatura. O Android sempre solicita confirmação antes de instalar.", style = MaterialTheme.typography.bodySmall)
                }
                "diagnostics" -> {
                    Text("DIAGNÓSTICOS", color = MaterialTheme.colorScheme.primary)
                    val errors = NebulaLanguage.diagnostics(value.text)
                    if (errors.isEmpty()) Text("Nenhum problema básico encontrado.")
                    else errors.forEach {
                        Text(it, color = Color(0xFFE6B56A), modifier = Modifier.padding(4.dp))
                    }
                    TextButton(onClick = { execute("check") }, enabled = !running) { Text("Executar análise semântica real") }
                }
                else -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TERMINAL NEBULA", color = MaterialTheme.colorScheme.primary)
                        if (running) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = !running, onClick = { execute("check") }) { Text("Check") }
                        TextButton(enabled = !running, onClick = { execute("run") }) { Text("Run") }
                        TextButton(enabled = !running, onClick = { execute("emit-c") }) { Text("Emit C") }
                    }
                    SelectionContainer {
                        Text(
                            terminalOutput,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            color = Color(0xFFE8E8EF),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    if (create) {
        AlertDialog(
            onDismissRequest = { create = false },
            title = { Text("Novo arquivo") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome .nbx") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        current = files.create(name)
                        value = TextFieldValue("")
                        entries = files.list()
                        page = "editor"
                        status = "Arquivo criado"
                    }.onFailure { status = it.message ?: "Nome inválido" }
                    create = false
                }) { Text("Criar") }
            },
            dismissButton = {
                TextButton(onClick = { create = false }) { Text("Cancelar") }
            }
        )
    }
}

private object Highlight : VisualTransformation {
    override fun filter(text: AnnotatedString) =
        TransformedText(NebulaLanguage.highlight(text.text), OffsetMapping.Identity)
}
