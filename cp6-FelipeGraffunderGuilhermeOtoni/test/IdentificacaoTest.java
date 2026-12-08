import ast.Bloco;
import ast.Chamada;
import ast.ChamadaCmd;
import ast.Id;
import ast.Procedimento;
import ast.Programa;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import visitor.Identificacao;
import symbols.Symbol;

public final class IdentificacaoTest {
    public static void main(String[] args) throws IOException {
        conferirPrograma("sombreamento");
        conferirPrograma("redeclaracao");
        conferirPrograma("nao-declarado");
        conferirPrograma("declarar-antes");
        conferirPrograma("recursao-mutua");
        conferirPrograma("parametros-corpo");
        conferirPrograma("espaco-de-nomes");
        conferirPrograma("multiplos-erros");
        conferirPrograma("procedimento-recursivo");
        conferirPrograma("fim-de-bloco");
        conferirIdentidadeDosVinculos();
        conferirRotinaAninhadaNaAst();
        conferirExpressaoLonga();
        verificar(Identificacao.identificar(analisar("")).usos.isEmpty(), "programa vazio");
        System.out.println("IdentificacaoTest: OK (10 programas e 4 verificações adicionais)");
    }

    private static void conferirPrograma(String nome) throws IOException {
        String fonte = Files.readString(Path.of("test/programas", nome + ".txt"), StandardCharsets.UTF_8);
        Identificacao.Resultado resultado = Identificacao.identificar(analisar(fonte));
        List<String> obtido = new ArrayList<>();
        for (Id uso : resultado.usos) {
            obtido.add(descreverUso(uso));
        }
        obtido.addAll(resultado.erros);
        Path arquivo = Path.of("test/esperado", "identificacao-" + nome + ".txt");
        List<String> esperado = Files.readAllLines(arquivo, StandardCharsets.UTF_8);
        if (!obtido.equals(esperado)) {
            throw new AssertionError(nome + "\nEsperado:\n" + String.join("\n", esperado)
                    + "\nObtido:\n" + String.join("\n", obtido));
        }
    }

    private static void conferirIdentidadeDosVinculos() {
        Programa programa = analisar("int a;\nint a;\na = a + ausente;");
        Identificacao.Resultado resultado = Identificacao.identificar(programa);
        Id alvo = resultado.usos.get(0);
        Id parcela = resultado.usos.get(1);
        Id ausente = resultado.usos.get(2);
        verificar(alvo.decl.decl == programa.itens.get(0), "vínculo aponta para o nó original");
        verificar(alvo.decl == parcela.decl, "usos compartilham o símbolo da primeira declaração");
        verificar(ausente.decl == null, "uso não declarado tem vínculo nulo");
        verificar(alvo.decl.type == null && alvo.decl.offset == null, "campos reservados inicialmente nulos");
    }

    private static void conferirRotinaAninhadaNaAst() {
        Id recursivo = new Id(3, 9, "local");
        Id interno = new Id(5, 5, "local");
        Id externo = new Id(7, 1, "local");
        Bloco corpo = new Bloco(2, 18, List.of(chamar(recursivo)));
        Procedimento local = new Procedimento(2, 5, "local", List.of(), corpo);
        Bloco bloco = new Bloco(1, 1, List.of(local, chamar(interno)));
        Programa programa = new Programa(1, 1, List.of(bloco, chamar(externo)));
        Identificacao.Resultado resultado = Identificacao.identificar(programa);
        verificar(recursivo.decl == interno.decl && interno.decl.decl == local,
                "rotina aninhada é visível em seu corpo e no bloco da declaração");
        verificar(interno.decl.level == 1, "nível do bloco da rotina aninhada");
        verificar(externo.decl == null, "rotina aninhada sai de escopo");
        verificar(resultado.erros.equals(List.of("linha 7: 'local' não declarado")),
                "somente a chamada fora do bloco falha");
    }

    private static ChamadaCmd chamar(Id nome) {
        Chamada chamada = new Chamada(nome.linha, nome.coluna, nome, List.of());
        return new ChamadaCmd(nome.linha, nome.coluna, chamada);
    }

    private static void conferirExpressaoLonga() {
        String fonte = "int a;\na = a" + " + a".repeat(20_000) + ";";
        Identificacao.Resultado resultado = Identificacao.identificar(analisar(fonte));
        verificar(resultado.erros.isEmpty(), "expressão longa sem erros de identificação");
        verificar(resultado.usos.size() == 20_002, "todos os identificadores da cadeia foram visitados");
    }

    private static Programa analisar(String fonte) {
        ResultadoParse resultado = new Parser(new Scanner(fonte)).parse();
        verificar(resultado.aceito(), "o caso deve passar pelo parser: " + resultado.erros);
        return resultado.arvore;
    }

    private static void verificar(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new AssertionError(mensagem);
        }
    }
    private static String descreverUso(Id uso) {
        Symbol simbolo = uso.decl;
        String prefixo = "linha " + uso.linha + ": " + uso.nome + " -> ";
        if (simbolo == null) {
            return prefixo + "?";
        }
        return prefixo + simbolo.name + "@" + simbolo.decl.linha
                + " (" + simbolo.kind + ", nível " + simbolo.level + ")";
    }
}
