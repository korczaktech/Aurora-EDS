package br.com.korczaktech.auroraeds.ui
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.IosShare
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
import br.com.korczaktech.auroraeds.editor.NebulaLanguage
import br.com.korczaktech.auroraeds.files.ProjectFiles
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AuroraApp() {
 val context=LocalContext.current
 val files=remember{ProjectFiles(context)}
 var current by remember{mutableStateOf<File?>(null)}
 var value by remember{mutableStateOf(TextFieldValue("funcao principal() -> vazio: {\\n    exibir(\\"Aurora EDS\\");\\n};"))}
 var entries by remember{mutableStateOf(files.list())}
 var page by remember{mutableStateOf("editor")}
 var create by remember{mutableStateOf(false)}
 var name by remember{mutableStateOf("principal.nbx")}
 var status by remember{mutableStateOf("Pronto")}
 val importLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null)runCatching{
   val text=context.contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()}?:error("Não foi possível ler o arquivo.")
   val imported=files.save(uri.lastPathSegment?.substringAfterLast('/')?:"importado.nbx",text)
   current=imported;value=TextFieldValue(text);entries=files.list();page="editor";status="Importado: \${imported.name}"
  }.onFailure{status=it.message?:"Falha na importação"}
 }
 val exportLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
  if(uri!=null)runCatching{
   context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use{it.write(value.text)}?:error("Não foi possível exportar.")
   status="Arquivo exportado."
  }.onFailure{status=it.message?:"Falha na exportação"}
 }
 val prefix=value.text.take(value.selection.start).substringAfterLast(' ').substringAfterLast('\\n').takeWhile{it.isLetterOrDigit()||it=='_'}
 val completions=if(prefix.length>=2)NebulaLanguage.suggestions(prefix)else emptyList()
 Scaffold(topBar={TopAppBar(title={Column{Text("Aurora EDS");Text(current?.name?:"Projeto Nebula",style=MaterialTheme.typography.labelSmall)}},actions={
  IconButton(onClick={create=true}){Icon(Icons.Default.Add,"Novo")}
  IconButton(onClick={val f=files.save(current?.name?:"principal.nbx",value.text);current=f;entries=files.list();status="Salvo: \${f.name}"}){Icon(Icons.Default.Save,"Salvar")}
  IconButton(onClick={importLauncher.launch(arrayOf("text/*","application/octet-stream"))}){Icon(Icons.Default.FileOpen,"Importar")}
  IconButton(onClick={exportLauncher.launch(current?.name?:"principal.nbx")}){Icon(Icons.Default.IosShare,"Exportar")}
  IconButton(onClick={page="files";entries=files.list()}){Icon(Icons.Default.FolderOpen,"Arquivos")}
 })},bottomBar={NavigationBar{
  NavigationBarItem(selected=page=="editor",onClick={page="editor"},icon={Text("N")},label={Text("Editor")})
  NavigationBarItem(selected=page=="files",onClick={page="files";entries=files.list()},icon={Text("▤")},label={Text("Arquivos")})
  NavigationBarItem(selected=page=="diagnostics",onClick={page="diagnostics"},icon={Text("!")},label={Text("Erros")})
 }}){padding->Column(Modifier.fillMaxSize().padding(padding).padding(12.dp)){
  when(page){
   "editor"->{
    Text("EDITOR · NBX",color=MaterialTheme.colorScheme.primary);Spacer(Modifier.height(8.dp))
    BasicTextField(value=value,onValueChange={value=it},modifier=Modifier.fillMaxWidth().weight(1f),textStyle=TextStyle(color=Color(0xFFE8E8EF),fontFamily=FontFamily.Monospace,fontSize=14.sp,lineHeight=22.sp),visualTransformation=HighlightTransformation,decorationBox={inner->Row(Modifier.fillMaxSize()){Column{repeat(value.text.count{it=='\\n'}+1){Text((it+1).toString().padStart(2,' '),color=Color.Gray,fontFamily=FontFamily.Monospace,fontSize=13.sp,modifier=Modifier.padding(end=12.dp))}};Box(Modifier.fillMaxSize()){inner()}}})
    if(completions.isNotEmpty()){Text("SUGESTÕES",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary);Row(Modifier.fillMaxWidth()){completions.take(4).forEach{word->TextButton(onClick={val before=value.text.take(value.selection.start).dropLast(prefix.length);val after=value.text.drop(value.selection.start);val updated=before+word+after;value=TextFieldValue(updated,androidx.compose.ui.text.TextRange(before.length+word.length))}){Text(word)}}}}
    Text(status,style=MaterialTheme.typography.labelSmall)
   }
   "files"->{
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("ARQUIVOS .NBX");TextButton(onClick={create=true}){Text("Novo")}}
    LazyColumn{items(entries){f->ListItem(headlineContent={Text(f.name)},supportingContent={Text(f.relativeTo(files.rootDirectory()).path)},trailingContent={TextButton(onClick={value=TextFieldValue(files.read(f));current=f;page="editor";status="Aberto: \${f.name}"}){Text("Abrir")}})}}
    if(entries.isEmpty())Text("Nenhum arquivo criado.")
   }
   else->{Text("DIAGNÓSTICOS",color=MaterialTheme.colorScheme.primary);val issues=NebulaLanguage.diagnostics(value.text);if(issues.isEmpty())Text("Nenhum problema básico encontrado.")else issues.forEach{Text(it,color=Color(0xFFE6B56A),modifier=Modifier.padding(4.dp))}}
  }
 }}
 if(create)AlertDialog(onDismissRequest={create=false},title={Text("Novo arquivo")},text={OutlinedTextField(value=name,onValueChange={name=it},label={Text("Nome .nbx")})},confirmButton={TextButton(onClick={runCatching{current=files.create(name);value=TextFieldValue("");entries=files.list();page="editor";status="Arquivo criado"}.onFailure{status=it.message?:"Nome inválido"};create=false}){Text("Criar")}},dismissButton={TextButton(onClick={create=false}){Text("Cancelar")}})
}
private object HighlightTransformation:VisualTransformation{override fun filter(text:AnnotatedString)=TransformedText(NebulaLanguage.highlight(text.text),OffsetMapping.Identity)}
