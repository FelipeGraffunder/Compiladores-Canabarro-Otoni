package visitor;

import ast.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.IdentityHashMap;
import types.Assinatura;
import types.TipoValor;
import symbols.StackSymbolTable;
import symbols.Symbol;
import symbols.Symbol.Kind;
import symbols.SymbolTable;

public final class Identificacao implements Visitor<Void> {
    public static final class Resultado {
        public final List<String> erros;
        public final List<Id> usos;
        public final Map<Node, Symbol> simbolos;

        private Resultado(List<String> erros, List<Id> usos, Map<Node, Symbol> simbolos) {
            this.erros = List.copyOf(erros);
            this.usos = List.copyOf(usos);
            this.simbolos = Map.copyOf(simbolos);
        }
    }

    private final SymbolTable tabela = new StackSymbolTable();
    private final List<String> erros = new ArrayList<>();
    private final List<Id> usos = new ArrayList<>();
    private final Deque<Runnable> pendentes = new ArrayDeque<>();

    private final boolean prepararTipos;
    private final Map<Node, Symbol> simbolos = new IdentityHashMap<>();

    private Identificacao(boolean prepararTipos) { this.prepararTipos = prepararTipos; }

    public static Resultado identificar(Programa programa) {
        return identificar(programa, false);
    }

    public static Resultado identificarParaTipos(Programa programa) {
        return identificar(programa, true);
    }

    private static Resultado identificar(Programa programa, boolean prepararTipos) {
        if (programa == null) {
            throw new IllegalArgumentException("A identificação requer uma AST válida");
        }
        Identificacao visitor = new Identificacao(prepararTipos);
        visitor.visitar(programa);
        while (!visitor.pendentes.isEmpty()) {
            visitor.pendentes.pop().run();
        }
        return new Resultado(visitor.erros, visitor.usos, visitor.simbolos);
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

    private Symbol declarar(String nome, Kind categoria, Node no) {
        Symbol simbolo = new Symbol(nome, categoria, no, tabela.level());
        simbolos.put(no, simbolo);
        if (!tabela.declare(simbolo)) {
            Symbol anterior = tabela.lookupLocal(nome);
            erros.add("linha " + no.linha + ": '" + nome
                    + "' já declarado neste escopo (linha " + anterior.decl.linha + ")");
        }
        return simbolo;
    }

    private void visitarRotina(String nome, Kind categoria, Node no,
                               List<Parametro> parametros, Bloco corpo, TipoValor retorno) {
        Symbol simbolo = declarar(nome, categoria, no);
        if (prepararTipos) {
            List<TipoValor> tipos = new ArrayList<>();
            for (Parametro parametro : parametros) tipos.add(TipoValor.de(parametro.tipo.nome));
            simbolo.assinatura = new Assinatura(tipos, retorno);
            simbolo.tipoValor = TipoValor.FUNCAO;
        }
        abrirEscopo();
        // O corpo inicial compartilha o escopo dos parâmetros.
        visitarLista(corpo.elementos);
        visitarLista(parametros);
    }

    private void tipar(Symbol simbolo, Tipo tipo) {
        simbolo.type = tipo;
        simbolo.tipoValor = TipoValor.de(tipo.nome);
    }

    private void intrinseca(String nome, Symbol.Intrinseca operacao) {
        Procedimento no = new Procedimento(0, 0, nome, List.of(), new Bloco(0, 0, List.of()));
        Symbol simbolo = declarar(nome, Kind.PROC, no);
        simbolo.intrinseca = operacao;
        simbolo.tipoValor = TipoValor.FUNCAO;
        simbolo.assinatura = new Assinatura(List.of(TipoValor.ERRO), TipoValor.VOID);
    }

    @Override
    public Void visitPrograma(Programa n) {
        abrirEscopo();
        if (prepararTipos) {
            intrinseca("print", Symbol.Intrinseca.PRINT);
            intrinseca("read", Symbol.Intrinseca.READ);
        }
        visitarLista(n.itens);
        return null;
    }

    @Override
    public Void visitVariavel(Variavel n) {
        if (prepararTipos) {
            // A ligação do inicializador vê somente declarações anteriores.
            pendentes.push(() -> tipar(declarar(n.nome, Kind.VAR, n), n.tipo));
            visitar(n.inicial);
        } else {
            declarar(n.nome, Kind.VAR, n);
            visitar(n.inicial);
        }
        return null;
    }

    @Override
    public Void visitFuncao(Funcao n) {
        visitarRotina(n.nome, Kind.FUNC, n, n.parametros, n.corpo, TipoValor.de(n.tipo.nome));
        return null;
    }

    @Override
    public Void visitProcedimento(Procedimento n) {
        visitarRotina(n.nome, Kind.PROC, n, n.parametros, n.corpo, TipoValor.VOID);
        return null;
    }

    @Override
    public Void visitParametro(Parametro n) {
        Symbol simbolo = declarar(n.nome, Kind.PARAM, n);
        if (prepararTipos) tipar(simbolo, n.tipo);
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
