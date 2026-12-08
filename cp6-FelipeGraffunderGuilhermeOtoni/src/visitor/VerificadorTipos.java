package visitor;

import ast.*;
import java.util.*;
import symbols.Symbol;
import types.*;
import static types.TipoValor.*;

/** Passada posterior à identificação: usa vínculos, sem consultar ou abrir escopos. */
public final class VerificadorTipos implements Visitor<TipoValor> {
    public static final class Resultado {
        public final List<Diagnostico> diagnosticos;
        public final List<String> erros;
        public final List<String> avisos;
        private Resultado(List<Diagnostico> diagnosticos) {
            List<Diagnostico> ordenados = new ArrayList<>(diagnosticos);
            ordenados.sort(Comparator.comparingInt((Diagnostico d) -> d.linha)
                    .thenComparingInt(d -> d.coluna));
            this.diagnosticos = List.copyOf(ordenados);
            List<String> erros = new ArrayList<>(), avisos = new ArrayList<>();
            for (Diagnostico d : ordenados) (d.aviso ? avisos : erros).add(d.toString());
            this.erros = List.copyOf(erros);
            this.avisos = List.copyOf(avisos);
        }
        public boolean aceito() { return erros.isEmpty(); }
        public String saida() {
            if (diagnosticos.isEmpty()) return "sem erros\n";
            StringBuilder texto = new StringBuilder();
            for (Diagnostico d : diagnosticos) texto.append(d).append('\n');
            return texto.toString();
        }
    }

    private final Map<Node, Symbol> simbolos;
    private final List<Diagnostico> diagnosticos = new ArrayList<>();
    private final Deque<Runnable> pendentes = new ArrayDeque<>();
    private final Map<Node, Boolean> retorna = new IdentityHashMap<>();
    private final Map<Expr, Symbol> alvosValidos = new IdentityHashMap<>();
    private final Set<Expr> alvos = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Chamada> comandos = Collections.newSetFromMap(new IdentityHashMap<>());
    private Set<Node> inicializadas = new HashSet<>();
    private Set<Node> avisadas = new HashSet<>();
    private Symbol funcaoCorrente;
    private int lacosAbertos;

    private VerificadorTipos(Map<Node, Symbol> simbolos) { this.simbolos = simbolos; }

    public static Resultado verificar(Programa programa, Identificacao.Resultado identificacao) {
        if (programa == null || identificacao == null)
            throw new IllegalArgumentException("A verificação requer AST e identificação válidas");
        for (Symbol simbolo : identificacao.simbolos.values())
            if (simbolo.tipoValor == null)
                throw new IllegalArgumentException("Use Identificacao.identificarParaTipos antes do verificador");
        VerificadorTipos v = new VerificadorTipos(identificacao.simbolos);
        // Os erros de nomes entram uma vez; Id.decl nulo somente propaga ERRO.
        for (String erro : identificacao.erros) {
            int fim = erro.indexOf(':');
            int linha = Integer.parseInt(erro.substring(6, fim));
            v.diagnosticos.add(new Diagnostico(linha, 0, false, erro.substring(fim + 2)));
        }
        v.visitar(programa);
        while (!v.pendentes.isEmpty()) v.pendentes.pop().run();
        return new Resultado(v.diagnosticos);
    }

    private void visitar(Node n) { if (n != null) pendentes.push(() -> n.accept(this)); }
    private void lista(List<? extends Node> nos) {
        for (int i = nos.size() - 1; i >= 0; i--) visitar(nos.get(i));
    }
    private TipoValor tipo(Expr e) { return e == null || e.tipoCalculado == null ? ERRO : e.tipoCalculado; }
    private TipoValor gravar(Expr e, TipoValor t) { e.tipoCalculado = t; return t; }
    private boolean retorna(Node n) { return Boolean.TRUE.equals(retorna.get(n)); }
    private void erro(Node n, String mensagem) {
        diagnosticos.add(new Diagnostico(n.linha, n.coluna, false, mensagem));
    }
    private void condicao(Expr e, String comando) {
        TipoValor t = tipo(e);
        if (t != ERRO && t != BOOL)
            erro(e, "condição de '" + comando + "' deve ser bool, mas é " + t);
    }
    private void atribuicao(Node n, String nome, TipoValor destino, TipoValor origem) {
        if (!RegrasTipos.atribuivel(destino, origem))
            erro(n, "atribuição a '" + nome + "': esperado " + destino + ", veio " + origem);
    }

    @Override public TipoValor visitPrograma(Programa n) { lista(n.itens); return VOID; }
    @Override public TipoValor visitTipo(Tipo n) { return TipoValor.de(n.nome); }
    @Override public TipoValor visitParametro(Parametro n) { inicializadas.add(n); return VOID; }
    @Override public TipoValor visitVariavel(Variavel n) {
        pendentes.push(() -> {
            TipoValor destino = TipoValor.de(n.tipo.nome);
            if (n.inicial != null) {
                TipoValor origem = tipo(n.inicial);
                atribuicao(n, n.nome, destino, origem);
                if (origem != ERRO && RegrasTipos.atribuivel(destino, origem)) inicializadas.add(n);
            }
        });
        visitar(n.inicial);
        return VOID;
    }
    private TipoValor rotina(Node n, List<Parametro> parametros, Bloco corpo) {
        Symbol externa = funcaoCorrente;
        int lacosExternos = lacosAbertos;
        Set<Node> estadoExterno = inicializadas, avisosExternos = avisadas;
        funcaoCorrente = simbolos.get(n);
        lacosAbertos = 0;
        inicializadas = new HashSet<>(estadoExterno);
        avisadas = new HashSet<>();
        pendentes.push(() -> {
            if (funcaoCorrente != null && funcaoCorrente.assinatura.retorno != VOID && !retorna(corpo))
                erro(n, "função '" + funcaoCorrente.name + "' pode terminar sem 'return'");
            funcaoCorrente = externa;
            lacosAbertos = lacosExternos;
            inicializadas = estadoExterno;
            avisadas = avisosExternos;
            retorna.put(n, false);
        });
        visitar(corpo);
        lista(parametros);
        return VOID;
    }
    @Override public TipoValor visitFuncao(Funcao n) { return rotina(n, n.parametros, n.corpo); }
    @Override public TipoValor visitProcedimento(Procedimento n) { return rotina(n, n.parametros, n.corpo); }
    @Override public TipoValor visitBloco(Bloco n) {
        pendentes.push(() -> {
            boolean garante = false;
            for (Node filho : n.elementos) garante |= retorna(filho);
            retorna.put(n, garante);
        });
        lista(n.elementos);
        return VOID;
    }
    @Override public TipoValor visitAtribuicao(Atribuicao n) {
        alvos.add(n.alvo);
        pendentes.push(() -> {
            TipoValor destino = tipo(n.alvo), origem = tipo(n.valor);
            atribuicao(n, n.alvo.nome, destino, origem);
            Symbol alvo = alvosValidos.get(n.alvo);
            if (alvo != null && origem != ERRO && RegrasTipos.atribuivel(destino, origem))
                inicializadas.add(alvo.decl);
        });
        visitar(n.valor);
        visitar(n.alvo);
        return VOID;
    }
    @Override public TipoValor visitSe(Se n) {
        pendentes.push(() -> {
            condicao(n.condicao, "if");
            Set<Node> antes = new HashSet<>(inicializadas);
            pendentes.push(() -> {
                Set<Node> aposEntao = new HashSet<>(inicializadas);
                inicializadas = new HashSet<>(antes);
                pendentes.push(() -> {
                    inicializadas.retainAll(aposEntao);
                    retorna.put(n, n.senao != null && retorna(n.entao) && retorna(n.senao));
                });
                visitar(n.senao);
            });
            visitar(n.entao);
        });
        visitar(n.condicao);
        return VOID;
    }
    @Override public TipoValor visitEnquanto(Enquanto n) {
        pendentes.push(() -> {
            condicao(n.condicao, "while");
            Set<Node> antes = new HashSet<>(inicializadas);
            lacosAbertos++;
            pendentes.push(() -> {
                inicializadas = antes;
                lacosAbertos--;
                // Mesmo while(true) é conservador: não garante retorno.
                retorna.put(n, false);
            });
            visitar(n.corpo);
        });
        visitar(n.condicao);
        return VOID;
    }
    @Override public TipoValor visitRetorno(Retorno n) {
        pendentes.push(() -> {
            retorna.put(n, true);
            if (funcaoCorrente == null) {
                erro(n, "'return' fora de função ou procedimento");
                return;
            }
            TipoValor esperado = funcaoCorrente.assinatura.retorno;
            if (esperado == VOID && n.valor != null) {
                if (tipo(n.valor) != ERRO) erro(n, "procedimento '" + funcaoCorrente.name + "' não devolve valor");
            } else if (esperado != VOID && n.valor == null) {
                erro(n, "'return' de '" + funcaoCorrente.name + "' exige valor " + esperado);
            } else if (n.valor != null && !RegrasTipos.atribuivel(esperado, tipo(n.valor))) {
                erro(n, "'" + funcaoCorrente.name + "' devolve " + esperado + ", mas 'return' dá " + tipo(n.valor));
            }
        });
        visitar(n.valor);
        return VOID;
    }
    @Override public TipoValor visitId(Id n) {
        Symbol s = n.decl;
        if (s == null) return gravar(n, ERRO);
        if (s.kind == Symbol.Kind.FUNC || s.kind == Symbol.Kind.PROC) {
            erro(n, alvos.contains(n) ? "'" + n.nome + "' é rotina: não pode receber valor"
                    : "nome de função '" + n.nome + "' exige parênteses");
            return gravar(n, ERRO);
        }
        alvosValidos.put(n, s);
        if (!alvos.contains(n) && !inicializadas.contains(s.decl) && avisadas.add(s.decl))
            diagnosticos.add(new Diagnostico(n.linha, n.coluna, true, "'" + n.nome + "' pode estar sem valor"));
        return gravar(n, s.tipoValor == null ? ERRO : s.tipoValor);
    }
    @Override public TipoValor visitLiteral(Literal n) { return gravar(n, TipoValor.de(n.tipo)); }
    @Override public TipoValor visitBin(Bin n) {
        pendentes.push(() -> {
            TipoValor a = tipo(n.esquerda), b = tipo(n.direita);
            TipoValor resultado = RegrasTipos.binario(n.operador, a, b);
            if (resultado == ERRO && a != ERRO && b != ERRO)
                erro(n, "tipos incompatíveis em '" + n.operador + "': " + a + " e " + b);
            gravar(n, resultado);
        });
        visitar(n.direita);
        visitar(n.esquerda);
        return ERRO;
    }
    @Override public TipoValor visitUnaria(Unaria n) {
        pendentes.push(() -> {
            TipoValor a = tipo(n.operando), resultado = RegrasTipos.unario(n.operador, a);
            if (resultado == ERRO && a != ERRO)
                erro(n, "tipo incompatível em '" + n.operador + "': " + a);
            gravar(n, resultado);
        });
        visitar(n.operando);
        return ERRO;
    }
    @Override public TipoValor visitChamadaCmd(ChamadaCmd n) {
        comandos.add(n.chamada);
        visitar(n.chamada);
        return VOID;
    }
    @Override public TipoValor visitChamada(Chamada n) {
        Symbol s = n.funcao.decl;
        if (s != null && s.intrinseca == Symbol.Intrinseca.READ)
            alvos.addAll(n.argumentos);
        pendentes.push(() -> conferirChamada(n, s));
        lista(n.argumentos);
        return ERRO;
    }
    private void conferirChamada(Chamada n, Symbol s) {
        if (s == null) { gravar(n.funcao, ERRO); gravar(n, ERRO); return; }
        if (s.kind != Symbol.Kind.FUNC && s.kind != Symbol.Kind.PROC) {
            gravar(n.funcao, s.tipoValor == null ? ERRO : s.tipoValor);
            erro(n, "'" + s.name + "' não é função (é " + s.tipoValor + ")");
            gravar(n, ERRO);
            return;
        }
        gravar(n.funcao, FUNCAO);
        Assinatura assinatura = s.assinatura;
        if (assinatura == null) { gravar(n, ERRO); return; }
        boolean falhou = false;
        if (n.argumentos.size() != assinatura.parametros.size()) {
            erro(n, "'" + s.name + "' espera " + assinatura.parametros.size()
                    + " argumento(s), recebeu " + n.argumentos.size());
            falhou = true;
        } else {
            for (int i = 0; i < n.argumentos.size(); i++) {
                Expr argumento = n.argumentos.get(i);
                TipoValor recebido = tipo(argumento), esperado = assinatura.parametros.get(i);
                if (recebido == ERRO) { falhou = true; continue; }
                if (s.intrinseca == Symbol.Intrinseca.READ) {
                    Symbol alvo = alvosValidos.get(argumento);
                    if (alvo == null) {
                        erro(argumento, "'read' exige variável ou parâmetro como alvo, veio " + recebido);
                        falhou = true;
                    } else if (recebido != INT && recebido != DOUBLE && recebido != CHAR) {
                        erro(argumento, "'read' não lê valores do tipo " + recebido);
                        falhou = true;
                    } else inicializadas.add(alvo.decl);
                } else if (!RegrasTipos.atribuivel(esperado, recebido)) {
                    erro(argumento, "argumento " + (i + 1) + " de '" + s.name
                            + "': esperado " + esperado + ", veio " + recebido);
                    falhou = true;
                }
            }
        }
        if (!falhou && assinatura.retorno == VOID && !comandos.contains(n)) {
            erro(n, "'" + s.name + "' é procedimento e não devolve valor");
            falhou = true;
        }
        gravar(n, falhou ? ERRO : assinatura.retorno);
    }
}
