import ast.Tipo;
import ast.Variavel;
import symbols.StackSymbolTable;
import symbols.Symbol;
import symbols.Symbol.Kind;
import symbols.SymbolTable;

public final class SymbolTableTest {
    public static void main(String[] args) {
        SymbolTable tabela = new StackSymbolTable();
        verificar(tabela.level() == -1, "nível da pilha vazia");
        verificar(tabela.lookup("a") == null, "busca na pilha vazia");
        verificar(tabela.lookupLocal("a") == null, "busca local na pilha vazia");
        try {
            tabela.closeScope();
            throw new AssertionError("fechar pilha vazia deve falhar");
        } catch (IllegalStateException e) {
            verificar("Não há escopo aberto para fechar".equals(e.getMessage()),
                    "mensagem ao fechar pilha vazia");
        }

        tabela.openScope();
        verificar(tabela.level() == 0, "nível global");
        Symbol global = variavel("a", 1, tabela.level());
        verificar(tabela.declare(global), "declaração global");
        verificar(tabela.lookup("a") == global, "busca global");
        verificar(tabela.lookupLocal("a") == global, "busca local no global");
        verificar(!tabela.declare(variavel("a", 2, tabela.level())), "redeclaração global");
        verificar(tabela.lookupLocal("a") == global, "primeira declaração preservada");

        tabela.openScope();
        verificar(tabela.level() == 1, "nível do bloco");
        verificar(tabela.lookupLocal("a") == null, "busca local ignora o global");
        verificar(tabela.lookup("a") == global, "busca encontra o global");
        Symbol interno = variavel("a", 3, tabela.level());
        Symbol temporario = variavel("b", 4, tabela.level());
        verificar(tabela.declare(interno), "sombreamento permitido");
        verificar(tabela.declare(temporario), "declaração só interna");
        verificar(tabela.lookup("a") == interno, "busca prioriza o bloco");
        verificar(tabela.lookupLocal("a") == interno, "busca local acha o símbolo interno");
        verificar(tabela.lookup("b") == temporario, "busca acha o temporário");
        verificar(tabela.lookup("ausente") == null, "nome inexistente");
        verificar(tabela.lookupLocal("ausente") == null, "nome local inexistente");

        tabela.closeScope();
        verificar(tabela.level() == 0, "volta ao nível global");
        verificar(tabela.lookup("a") == global, "global volta a ficar visível");
        verificar(tabela.lookup("b") == null, "temporário saiu do escopo");
        tabela.closeScope();
        verificar(tabela.level() == -1, "fechamento do escopo global");
        verificar(tabela.lookup("a") == null, "global saiu da pilha");
        System.out.println("SymbolTableTest: OK");
    }

    private static Symbol variavel(String nome, int linha, int nivel) {
        Variavel no = new Variavel(linha, 1, new Tipo(linha, 1, "int"), nome, null);
        return new Symbol(nome, Kind.VAR, no, nivel);
    }

    private static void verificar(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new AssertionError(mensagem);
        }
    }
}
