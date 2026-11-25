import ast.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import types.TipoValor;
import visitor.*;
import static types.TipoValor.*;

public final class TiposTest {
    private static int combinacoes;
    private static final TipoValor[] BASICOS = {INT, DOUBLE, BOOL, CHAR, STRING};
    private static final String[] LEXEMAS = {"1", "1.5", "true", "'a'", "texto"};

    public static void main(String[] args) throws Exception {
        conferirProgramas();
        conferirOperadoresSemParser();
        conferirAtribuicoesSemParser();
        conferirCadeiaLonga();
        conferirInicializador();
        System.out.println("TiposTest: OK (12 programas, " + (combinacoes - 2)
                + " combinações de operadores/atribuição na AST, duas cadeias longas e robustez)");
    }
    private static void conferirProgramas() throws Exception {
        List<Path> programas = new ArrayList<>();
        try (DirectoryStream<Path> arquivos = Files.newDirectoryStream(Path.of("test/programas"), "cp5-*.txt")) {
            for (Path arquivo : arquivos) programas.add(arquivo);
        }
        programas.sort(Comparator.naturalOrder());
        verificar(programas.size() == 12, "12 programas específicos do CP5");
        for (Path arquivo : programas) {
            Programa programa = analisar(Files.readString(arquivo, StandardCharsets.UTF_8));
            VerificadorTipos.Resultado resultado = conferir(programa);
            String esperado = Files.readString(Path.of("test/esperado", arquivo.getFileName().toString()),
                    StandardCharsets.UTF_8).replace("\r\n", "\n");
            verificar(resultado.saida().equals(esperado), arquivo.getFileName()
                    + "\nEsperado:\n" + esperado + "Obtido:\n" + resultado.saida());
            verificar(resultado.aceito() == resultado.erros.isEmpty(), "avisos não rejeitam a entrada");
            String reimpresso = new Reimpressora().imprimir(programa);
            verificar(new Impressora().imprimir(programa).equals(new Impressora().imprimir(analisar(reimpresso))),
                    "round-trip com funções aninhadas: " + arquivo);
        }
    }
    private static void conferirOperadoresSemParser() {
        // Oráculos tabulados: linhas e colunas na ordem int,double,bool,char,string.
        TipoValor E = ERRO, I = INT, D = DOUBLE, B = BOOL;
        TipoValor[][] aritmetica = {
            {I,D,E,E,E}, {D,D,E,E,E}, {E,E,E,E,E}, {E,E,E,E,E}, {E,E,E,E,E}};
        TipoValor[][] resto = {
            {I,E,E,E,E}, {E,E,E,E,E}, {E,E,E,E,E}, {E,E,E,E,E}, {E,E,E,E,E}};
        TipoValor[][] relacional = {
            {B,B,E,E,E}, {B,B,E,E,E}, {E,E,E,E,E}, {E,E,E,B,E}, {E,E,E,E,E}};
        TipoValor[][] igualdade = {
            {B,B,E,E,E}, {B,B,E,E,E}, {E,E,B,E,E}, {E,E,E,B,E}, {E,E,E,E,B}};
        TipoValor[][] logica = {
            {E,E,E,E,E}, {E,E,E,E,E}, {E,E,B,E,E}, {E,E,E,E,E}, {E,E,E,E,E}};
        Map<String, TipoValor[][]> tabelas = new LinkedHashMap<>();
        for (String op : List.of("+", "-", "*", "/")) tabelas.put(op, aritmetica);
        tabelas.put("%", resto);
        for (String op : List.of("<", "<=", ">", ">=")) tabelas.put(op, relacional);
        for (String op : List.of("==", "!=")) tabelas.put(op, igualdade);
        for (String op : List.of("&&", "||")) tabelas.put(op, logica);
        tabelas.forEach((op, matriz) -> {
            for (int i = 0; i < BASICOS.length; i++) for (int j = 0; j < BASICOS.length; j++) {
                Bin expressao = new Bin(1, 1, literal(i), op, literal(j));
                conferirExpressao(expressao, matriz[i][j], op + " " + BASICOS[i] + "," + BASICOS[j]);
                verificar(expressao.esquerda.tipoCalculado == BASICOS[i]
                        && expressao.direita.tipoCalculado == BASICOS[j], "tipos gravados nos filhos");
            }
        });
        TipoValor[][] unarios = {{I,D,E,E,E}, {I,D,E,E,E}, {E,E,B,E,E}};
        List<String> operadores = List.of("+", "-", "!");
        for (int op = 0; op < operadores.size(); op++) for (int i = 0; i < BASICOS.length; i++)
            conferirExpressao(new Unaria(1, 1, operadores.get(op), literal(i)), unarios[op][i],
                    operadores.get(op) + BASICOS[i]);
    }
    private static Literal literal(int indice) {
        return new Literal(1, 1, BASICOS[indice].toString(), LEXEMAS[indice]);
    }
    private static void conferirAtribuicoesSemParser() {
        boolean[][] aceita = {
            {true,false,false,false,false}, {true,true,false,false,false},
            {false,false,true,false,false}, {false,false,false,true,false},
            {false,false,false,false,true}};
        for (int destino = 0; destino < BASICOS.length; destino++) {
            for (int origem = 0; origem < BASICOS.length; origem++) {
                Variavel declaracao = new Variavel(1, 1, new Tipo(1, 1, BASICOS[destino].toString()), "x", null);
                Id alvo = new Id(2, 1, "x");
                Literal valor = literal(origem);
                Programa programa = new Programa(1, 1, List.of(declaracao,
                        new Atribuicao(2, 1, alvo, valor)));
                VerificadorTipos.Resultado resultado = conferir(programa);
                verificar(resultado.erros.size() == (aceita[destino][origem] ? 0 : 1),
                        "atribuição " + BASICOS[destino] + " <- " + BASICOS[origem]);
                verificar(alvo.tipoCalculado == BASICOS[destino] && valor.tipoCalculado == BASICOS[origem],
                        "promoção não apaga o tipo original dos operandos");
                verificar(resultado.avisos.isEmpty(), "alvo não é leitura de variável sem valor");
                combinacoes++;
            }
        }
    }
    private static void conferirExpressao(Expr expressao, TipoValor esperado, String caso) {
        Tipo tipo = new Tipo(1, 1, (esperado == ERRO ? INT : esperado).toString());
        Programa programa = new Programa(1, 1, List.of(new Variavel(1, 1, tipo, "resultado", expressao)));
        VerificadorTipos.Resultado resultado = conferir(programa);
        verificar(expressao.tipoCalculado == esperado, "tipo: " + caso);
        verificar(resultado.erros.size() == (esperado == ERRO ? 1 : 0), "sem cascata: " + caso);
        verificar(resultado.avisos.isEmpty(), "operadores com literais não avisam");
        combinacoes++;
    }
    private static void conferirCadeiaLonga() {
        Expr cadeia = literal(0);
        for (int i = 0; i < 20_000; i++) cadeia = new Bin(1, 1, cadeia, "+", literal(0));
        conferirExpressao(cadeia, INT, "20 mil operadores");
        Expr invalida = new Bin(1, 1, literal(2), "+", literal(0));
        for (int i = 0; i < 20_000; i++) invalida = new Bin(1, 1, invalida, "+", literal(0));
        conferirExpressao(invalida, ERRO, "20 mil operadores com erro único");
    }
    private static void conferirInicializador() {
        Variavel externa = new Variavel(1, 1, new Tipo(1, 1, "int"), "x", literal(0));
        Id uso = new Id(3, 10, "x");
        Variavel interna = new Variavel(3, 1, new Tipo(3, 1, "int"), "x", uso);
        Programa programa = new Programa(1, 1, List.of(externa, new Bloco(2, 1, List.of(interna))));
        Identificacao.Resultado nomes = Identificacao.identificarParaTipos(programa);
        verificar(uso.decl.decl == externa, "inicializador é identificado antes do novo nome");
        verificar(VerificadorTipos.verificar(programa, nomes).diagnosticos.isEmpty(), "sem aviso espúrio no sombreamento");
        Id semDeclaracao = new Id(1, 1, "inexistente");
        Variavel variavel = new Variavel(1, 1, new Tipo(1, 1, "int"), "inexistente", semDeclaracao);
        verificar(conferir(new Programa(1, 1, List.of(variavel))).erros.size() == 1,
                "autoinicialização não inventa declaração nem duplica erro");
        Variavel semValor = new Variavel(1, 1, new Tipo(1, 1, "int"), "pendente", null);
        Id leitura1 = new Id(2, 1, "pendente"), leitura2 = new Id(2, 10, "pendente");
        Variavel copia = new Variavel(2, 1, new Tipo(2, 1, "int"), "copia",
                new Bin(2, 1, leitura1, "+", leitura2));
        VerificadorTipos.Resultado avisos = conferir(new Programa(1, 1, List.of(semValor, copia)));
        verificar(avisos.aceito() && avisos.erros.isEmpty() && avisos.avisos.size() == 1,
                "aviso único não rejeita nem transforma leitura em erro");
        verificar(leitura1.tipoCalculado == INT && leitura2.tipoCalculado == INT,
                "avisos conservam os tipos das expressões");
    }
    private static Programa analisar(String fonte) {
        ResultadoParse resultado = new Parser(new Scanner(fonte)).parse();
        verificar(resultado.aceito(), "parser rejeitou: " + resultado.erros);
        return resultado.arvore;
    }
    private static VerificadorTipos.Resultado conferir(Programa programa) {
        return VerificadorTipos.verificar(programa, Identificacao.identificarParaTipos(programa));
    }
    private static void verificar(boolean condicao, String mensagem) {
        if (!condicao) throw new AssertionError(mensagem);
    }
}
