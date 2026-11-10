package visitor;

import ast.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import symbols.StackSymbolTable;
import symbols.Symbol;
import symbols.Symbol.Kind;
import symbols.SymbolTable;

public final class Identificacao implements Visitor<Void> {
    public static final class Resultado {
        public final List<String> erros;
        public final List<Id> usos;

        private Resultado(List<String> erros, List<Id> usos) {
            this.erros = List.copyOf(erros);
            this.usos = List.copyOf(usos);
        }
    }

    private final SymbolTable tabela = new StackSymbolTable();
    private final List<String> erros = new ArrayList<>();
    private final List<Id> usos = new ArrayList<>();
    private final Deque<Runnable> pendentes = new ArrayDeque<>();

    private Identificacao() {}

    public static Resultado identificar(Programa programa) {
        if (programa == null) {
            throw new IllegalArgumentException("A identificação requer uma AST válida");
        }
        Identificacao visitor = new Identificacao();
        visitor.visitar(programa);
        while (!visitor.pendentes.isEmpty()) {
            visitor.pendentes.pop().run();
        }
        return new Resultado(visitor.erros, visitor.usos);
    }

    // A pilha mantém a ordem do texto sem depender da recursão de Java para
    // percorrer cadeias longas de operadores que o parser aceita.
    private void visitar(Node no) {
        if (no != null) {
            pendentes.push(() -> no.accept(this));
        }
    }

    private void visitarLista(List<? extends Node> nos) {
        for (int i = nos.size() - 1; i >= 0; i--) {
            visitar(nos.get(i));
        }
    }

    private void abrirEscopo() {
        tabela.openScope();
        pendentes.push(tabela::closeScope);
    }

    private void declarar(String nome, Kind categoria, Node no) {
        Symbol simbolo = new Symbol(nome, categoria, no, tabela.level());
        if (!tabela.declare(simbolo)) {
            Symbol anterior = tabela.lookupLocal(nome);
            erros.add("linha " + no.linha + ": '" + nome
                    + "' já declarado neste escopo (linha " + anterior.decl.linha + ")");
        }
    }

    private void visitarRotina(String nome, Kind categoria, Node no,
                               List<Parametro> parametros, Bloco corpo) {
        declarar(nome, categoria, no);
        abrirEscopo();
        // O corpo inicial compartilha o escopo dos parâmetros.
        visitarLista(corpo.elementos);
        visitarLista(parametros);
    }

    @Override
    public Void visitPrograma(Programa n) {
        abrirEscopo();
        visitarLista(n.itens);
        return null;
    }

    @Override
    public Void visitVariavel(Variavel n) {
        declarar(n.nome, Kind.VAR, n);
        visitar(n.inicial);
        return null;
    }

    @Override
    public Void visitFuncao(Funcao n) {
        visitarRotina(n.nome, Kind.FUNC, n, n.parametros, n.corpo);
        return null;
    }

    @Override
    public Void visitProcedimento(Procedimento n) {
        visitarRotina(n.nome, Kind.PROC, n, n.parametros, n.corpo);
        return null;
    }

    @Override
    public Void visitParametro(Parametro n) {
        declarar(n.nome, Kind.PARAM, n);
        return null;
    }

    @Override
    public Void visitTipo(Tipo n) {
        return null;
    }

    @Override
    public Void visitBloco(Bloco n) {
        abrirEscopo();
        visitarLista(n.elementos);
        return null;
    }

    @Override
    public Void visitAtribuicao(Atribuicao n) {
        visitar(n.valor);
        visitar(n.alvo);
        return null;
    }

    @Override
    public Void visitSe(Se n) {
        visitar(n.senao);
        visitar(n.entao);
        visitar(n.condicao);
        return null;
    }

    @Override
    public Void visitEnquanto(Enquanto n) {
        visitar(n.corpo);
        visitar(n.condicao);
        return null;
    }

    @Override
    public Void visitChamadaCmd(ChamadaCmd n) {
        visitar(n.chamada);
        return null;
    }

    @Override
    public Void visitRetorno(Retorno n) {
        visitar(n.valor);
        return null;
    }

    @Override
    public Void visitId(Id n) {
        n.decl = tabela.lookup(n.nome);
        usos.add(n);
        if (n.decl == null) {
            erros.add("linha " + n.linha + ": '" + n.nome + "' não declarado");
        }
        return null;
    }

    @Override
    public Void visitLiteral(Literal n) {
        return null;
    }

    @Override
    public Void visitBin(Bin n) {
        visitar(n.direita);
        visitar(n.esquerda);
        return null;
    }

    @Override
    public Void visitUnaria(Unaria n) {
        visitar(n.operando);
        return null;
    }

    @Override
    public Void visitChamada(Chamada n) {
        visitarLista(n.argumentos);
        visitar(n.funcao);
        return null;
    }
}
