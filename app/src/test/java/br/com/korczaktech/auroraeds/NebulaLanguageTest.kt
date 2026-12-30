package br.com.korczaktech.auroraeds
import br.com.korczaktech.auroraeds.editor.NebulaLanguage
import org.junit.Assert.*
import org.junit.Test
class NebulaLanguageTest{@Test fun keyword(){assertTrue(NebulaLanguage.keywords.contains("publico"))};@Test fun completion(){assertTrue(NebulaLanguage.suggestions("func").contains("funcao"))};@Test fun missingSemicolon(){assertTrue(NebulaLanguage.diagnostics("variavel x: i32 = 1").isNotEmpty())};@Test fun validDeclaration(){assertTrue(NebulaLanguage.diagnostics("variavel x: i32 = 1;").isEmpty())}}
