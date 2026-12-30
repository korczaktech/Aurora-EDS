package br.com.korczaktech.auroraeds.files
import android.content.Context
import java.io.File
class ProjectFiles(context:Context){private val root=File(context.filesDir,"projects").apply{mkdirs()};fun list():List<File> = root.walkTopDown().filter{it.isFile&&it.extension=="nbx"}.toList();fun read(f:File)=f.readText();fun save(name:String,content:String):File{val n=name.substringAfterLast('/').substringAfterLast('\\').let{if(it.endsWith(".nbx"))it else "$it.nbx"};require(n.matches(Regex("[\\p{L}\\p{N}_ .-]+\\.nbx")));return File(root,n).apply{writeText(content)}};fun create(name:String)=save(name,"");fun rootDirectory()=root}
