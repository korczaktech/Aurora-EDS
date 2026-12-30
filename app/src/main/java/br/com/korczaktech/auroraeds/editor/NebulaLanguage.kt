package br.com.korczaktech.auroraeds.editor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.withStyle
object NebulaLanguage {
 val keywords=setOf("variavel","var","constante","const","global","publico","pub","privado","priv","modulo","importar","estrutura","interface","implementar","novo","proprio","sinonimo","sin","funcao","se","senao","enquanto","para","em","parar","pare","continuar","continue","combinar","caso","padrao","retornar","retorne","e","ou","nao","verdadeiro","falso","nulo","exibir","mostrar","escrever","emitir","saida","leitura","escrita","argumentos_cli","lista","classe")
 val types=setOf("i8","i16","i32","i64","u8","u16","u32","u64","inteiro_i8","inteiro_i16","inteiro_i32","inteiro_i64","inteiro_u8","inteiro_u16","inteiro_u32","inteiro_u64","d32","d64","booleano","caractere","car","texto","vazio")
 private val pattern=Regex("""//[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|[0-9]+(?:\.[0-9]+)?|[\p{L}_][\p{L}\p{N}_]*|==|!=|<=|>=|->|[+*/%=<>!&|:-]""")
 val snippets=mapOf(
  "funcao" to "funcao nome() -> vazio: {\n    \n};",
  "estrutura" to "estrutura Nome: {\n    campo: texto;\n};",
  "se" to "se (condicao): {\n    \n};",
  "enquanto" to "enquanto (condicao): {\n    \n};",
  "para" to "para item em lista: {\n    \n};"
 )
 fun snippet(trigger:String):String?=snippets[trigger]
 fun highlight(s:String):AnnotatedString=buildAnnotatedString{var p=0;pattern.findAll(s).forEach{m->append(s.substring(p,m.range.first));val w=m.value;val c=when{w.startsWith("//")||w.startsWith("/*")->Color(0xFF78836F);w.startsWith("\"")||w.startsWith("'")->Color(0xFFCE9A70);w.firstOrNull()?.isDigit()==true->Color(0xFFB9A0E8);w in keywords->Color(0xFF9B8CFF);w in types||w.startsWith("lista_")->Color(0xFF79D7C8);else->Color(0xFFE8E8EF)};withStyle(SpanStyle(color=c)){append(w)};p=m.range.last+1};append(s.substring(p))}
 fun suggestions(prefix: String): List<String> =(keywords+types).filter{it.startsWith(prefix)}.sorted().take(12)
 fun diagnostics(s:String):List<String>{val out=mutableListOf<String>();s.lines().forEachIndexed{i,line->val t=line.trim();if(t.isNotEmpty()&&!t.startsWith("//")&&!t.startsWith("/*")&&!t.endsWith(";")&&!t.endsWith("{")&&!t.endsWith("}")&&!t.startsWith("*"))out.add("Linha "+(i+1)+": verifique o terminador ';'.")};if(s.count{it=='{'}!=s.count{it=='}'})out.add("Quantidade de chaves não corresponde.");return out}
}
