package codegen;

import ast.*;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import symbols.Symbol;
import types.TipoValor;
import visitor.Identificacao;
import visitor.Visitor;

/** Gera TAM textual para a AST identificada e verificada pelo CP5. */
public final class CodeGen implements Visitor<Void> {
    private static final class Frame {
        final int level;
        final Symbol owner;
        final int arguments;
        int nextLocal = 3;
        Frame(int level, Symbol owner, int arguments) {
            this.level = level; this.owner = owner; this.arguments = arguments;
        }
    }

    private final Emitter emitter = new Emitter();
    private final Map<Node, Symbol> symbols;
    private final Map<Symbol, Label> entries = new IdentityHashMap<>();
    private final Map<Symbol, Integer> routineLevels = new IdentityHashMap<>();
    private final Map<Symbol, Symbol> routineParents = new IdentityHashMap<>();
    private final Map<Symbol, Integer> routineArguments = new IdentityHashMap<>();
    private final Map<Node, Symbol> variableOwners = new IdentityHashMap<>();
    private final Map<Node, Frame> routineFrames = new IdentityHashMap<>();
    private final Map<Symbol, Integer> offsets = new IdentityHashMap<>();
    private int globalNext;
    private int globalWords;
    private int currentLevel;
    private int currentArguments;
    private Symbol currentRoutine;

    private CodeGen(Identificacao.Resultado identification) {
        this.symbols = identification.simbolos;
    }

    public static String gerar(Programa programa, Identificacao.Resultado identification) {
        if (programa == null || identification == null)
            throw new IllegalArgumentException("A geração requer AST e identificação válidas");
        CodeGen gen = new CodeGen(identification);
        gen.allocate(programa, null);
        gen.emitter.emitJump("JUMP", null, gen.mainEntry);
        for (Node item : programa.itens) {
            if (item instanceof Funcao || item instanceof Procedimento) item.accept(gen);
        }
        gen.emitter.place(gen.mainEntry);
        for (Node item : programa.itens) {
            if (!(item instanceof Funcao) && !(item instanceof Procedimento)) item.accept(gen);
        }
        Node main = null;
        for (Node item : programa.itens) {
            if (item instanceof Funcao && ((Funcao) item).nome.equals("main")) main = item;
            if (item instanceof Procedimento && ((Procedimento) item).nome.equals("main")) main = item;
        }
        if (main != null) {
            List<Parametro> params = main instanceof Funcao ? ((Funcao) main).parametros : ((Procedimento) main).parametros;
            if (!params.isEmpty()) throw new GenerationException(main.linha, "main deve ser declarada sem parâmetros");
            Symbol symbol = gen.symbols.get(main);
            Label entry = gen.entries.get(symbol);
            gen.emitter.emit("CALL(SB) " + entry.address + "[CB]");
            if (symbol.kind == Symbol.Kind.FUNC) gen.emitter.emit("POP(0) 1");
        }
        if (gen.globalWords > 0) gen.emitter.emit("POP(0) " + gen.globalWords);
        gen.emitter.emit("HALT");
        return gen.emitter.listing();
    }

    private final Label mainEntry = new Label();

    /** Reserva endereços estaticamente para que declarações em blocos possam ser endereçadas. */
    private void allocate(Node node, Frame frame) {
        if (node == null) return;
        if (node instanceof Programa) {
            for (Node item : ((Programa) node).itens) {
                allocate(item, null);
                if (item instanceof Variavel) globalWords = globalNext;
            }
        } else if (node instanceof Variavel) {
            Variavel v = (Variavel) node;
            Symbol s = symbols.get(v);
            if (s != null) {
                int offset = frame == null ? globalNext++ : frame.nextLocal++;
                offsets.put(s, offset);
                variableOwners.put(v, frame == null ? null : frame.owner);
            }
            allocate(v.inicial, frame);
        } else if (node instanceof Funcao) {
            Funcao f = (Funcao) node;
            Symbol s = symbols.get(f);
            int depth = frame == null ? 0 : frame.level + 1;
            Frame next = new Frame(depth, s, f.parametros.size());
            routineFrames.put(f, next);
            if (s != null) {
                entries.put(s, new Label());
                routineLevels.put(s, depth);
                routineParents.put(s, frame == null ? null : frame.owner);
                routineArguments.put(s, f.parametros.size());
            }
            int count = f.parametros.size();
            for (int i = 0; i < count; i++) {
                Symbol p = symbols.get(f.parametros.get(i));
                if (p != null) {
                    offsets.put(p, i - count);
                    variableOwners.put(f.parametros.get(i), s);
                }
            }
            allocate(f.corpo, next);
        } else if (node instanceof Procedimento) {
            Procedimento f = (Procedimento) node;
            Symbol s = symbols.get(f);
            int depth = frame == null ? 0 : frame.level + 1;
            Frame next = new Frame(depth, s, f.parametros.size());
            routineFrames.put(f, next);
            if (s != null) {
                entries.put(s, new Label());
                routineLevels.put(s, depth);
                routineParents.put(s, frame == null ? null : frame.owner);
                routineArguments.put(s, f.parametros.size());
            }
            int count = f.parametros.size();
            for (int i = 0; i < count; i++) {
                Symbol p = symbols.get(f.parametros.get(i));
                if (p != null) {
                    offsets.put(p, i - count);
                    variableOwners.put(f.parametros.get(i), s);
                }
            }
            allocate(f.corpo, next);
        } else if (node instanceof Bloco) {
            int saved = frame == null ? globalNext : frame.nextLocal;
            for (Node child : ((Bloco) node).elementos) allocate(child, frame);
            if (frame == null) globalNext = saved;
            else frame.nextLocal = saved;
        } else if (node instanceof Se) {
            Se x = (Se) node; allocate(x.entao, frame); allocate(x.senao, frame);
        } else if (node instanceof Enquanto) allocate(((Enquanto) node).corpo, frame);
    }

    private void emitRoutine(Node declaration, String name, List<Parametro> params, Bloco body, boolean procedure) {
        Symbol function = symbols.get(declaration);
        Label entry = entries.get(function);
        Label after = new Label();
        boolean nested = currentRoutine != null;
        if (nested) emitter.emitJump("JUMP", null, after);
        emitter.place(entry);

        Symbol previousRoutine = currentRoutine;
        int previousLevel = currentLevel;
        int previousArguments = currentArguments;
        currentRoutine = function;
        currentLevel = routineLevels.getOrDefault(function, previousLevel + (previousRoutine == null ? 0 : 1));
        currentArguments = routineArguments.getOrDefault(function, params.size());
        body.accept(this);
        // Procedures may fall through. Functions are rejected by CP5 unless all paths return.
        if (procedure && !guaranteesReturn(body)) emitter.emit("RETURN(0) " + currentArguments);

        currentRoutine = previousRoutine;
        currentLevel = previousLevel;
        currentArguments = previousArguments;
        if (nested) emitter.place(after);
    }

    private static boolean guaranteesReturn(Node node) {
        if (node instanceof Retorno) return true;
        if (node instanceof Bloco) {
            for (Node child : ((Bloco) node).elementos) if (guaranteesReturn(child)) return true;
        } else if (node instanceof Se) {
            Se branch = (Se) node;
            return branch.senao != null && guaranteesReturn(branch.entao) && guaranteesReturn(branch.senao);
        }
        return false;
    }

    private String regFor(Symbol symbol) {
        if (symbol == null) throw new IllegalStateException("identificador sem declaração associada");
        Integer offset = offsets.get(symbol);
        if (offset == null) throw new IllegalStateException("símbolo sem deslocamento: " + symbol.name);
        Symbol owner = variableOwners.get(symbol.decl);
        if (owner == null) return "SB";
        int ownerLevel = routineLevels.getOrDefault(owner, 0);
        int delta = currentLevel - ownerLevel;
        return delta <= 0 ? "LB" : "L" + delta;
    }

    private int offset(Symbol symbol) { return offsets.getOrDefault(symbol, 0); }
    private String address(Symbol s) { return offset(s) + "[" + regFor(s) + "]"; }
    private void callPrimitive(String primitive) { emitter.emit("CALL " + primitive + "[PB]"); }

    private static String primitive(String op) {
        switch (op) {
            case "+": return "add"; case "-": return "sub";
            case "*": return "mult"; case "/": return "div"; case "%": return "mod";
            case "<": return "lt"; case "<=": return "le"; case ">": return "gt"; case ">=": return "ge";
            case "==": return "eq"; case "!=": return "ne";
            default: throw new IllegalArgumentException("operador TAM desconhecido: " + op);
        }
    }

    @Override public Void visitPrograma(Programa n) { return null; }
    @Override public Void visitTipo(Tipo n) { return null; }
    @Override public Void visitParametro(Parametro n) { return null; }

    @Override public Void visitVariavel(Variavel n) {
        Symbol s = symbols.get(n);
        requireWordType(s == null ? TipoValor.ERRO : s.tipoValor, n.linha);
        if (n.inicial == null) emitter.emit("PUSH 1");
        else n.inicial.accept(this); // o valor inicial ocupa diretamente a posição reservada
        return null;
    }

    @Override public Void visitFuncao(Funcao n) { emitRoutine(n, n.nome, n.parametros, n.corpo, false); return null; }
    @Override public Void visitProcedimento(Procedimento n) { emitRoutine(n, n.nome, n.parametros, n.corpo, true); return null; }

    @Override public Void visitBloco(Bloco n) {
        int locals = 0;
        for (Node item : n.elementos) {
            item.accept(this);
            if (item instanceof Variavel) locals++;
        }
        if (locals > 0 && !guaranteesReturn(n)) emitter.emit("POP(0) " + locals);
        return null;
    }

    @Override public Void visitAtribuicao(Atribuicao n) {
        requireWordType(n.alvo.decl == null ? TipoValor.ERRO : n.alvo.decl.tipoValor, n.linha);
        n.valor.accept(this);
        emitter.emit("STORE(1) " + address(n.alvo.decl));
        return null;
    }

    @Override public Void visitSe(Se n) {
        Label otherwise = new Label();
        Label end = new Label();
        n.condicao.accept(this);
        emitter.emitJump("JUMPIF", 0, otherwise);
        n.entao.accept(this);
        if (n.senao != null) {
            emitter.emitJump("JUMP", null, end);
            emitter.place(otherwise);
            n.senao.accept(this);
            emitter.place(end);
        } else emitter.place(otherwise);
        return null;
    }

    @Override public Void visitEnquanto(Enquanto n) {
        Label test = new Label();
        Label end = new Label();
        emitter.place(test);
        n.condicao.accept(this);
        emitter.emitJump("JUMPIF", 0, end);
        n.corpo.accept(this);
        emitter.emitJump("JUMP", null, test);
        emitter.place(end);
        return null;
    }

    @Override public Void visitChamadaCmd(ChamadaCmd n) {
        Chamada c = n.chamada;
        c.accept(this);
        Symbol s = c.funcao.decl;
        if (s != null && s.kind == Symbol.Kind.FUNC) emitter.emit("POP(0) 1");
        return null;
    }

    @Override public Void visitRetorno(Retorno n) {
        if (n.valor != null) n.valor.accept(this);
        int resultWords = n.valor == null ? 0 : 1;
        emitter.emit("RETURN(" + resultWords + ") " + currentArguments);
        return null;
    }

    @Override public Void visitId(Id n) {
        Symbol s = n.decl;
        if (s == null) throw new IllegalStateException("identificador não resolvido: " + n.nome);
        requireWordType(s.tipoValor, n.linha);
        emitter.emit("LOAD(1) " + address(s));
        return null;
    }

    @Override public Void visitLiteral(Literal n) {
        switch (n.tipo) {
            case "int":
                if (n.lexema.indexOf('.') >= 0)
                    throw new GenerationException(n.linha, "double não tem representação definida na TAM deste projeto");
                emitter.emit("LOADL " + parseInteger(n.lexema, n.linha));
                break;
            case "char":
                emitter.emit("LOADL " + charValue(n.lexema, n.linha));
                break;
            case "string":
                throw new GenerationException(n.linha, "string só é aceita como argumento literal de print");
            default:
                if (n.lexema.equals("true")) emitter.emit("LOADL 1");
                else if (n.lexema.equals("false")) emitter.emit("LOADL 0");
                else throw new GenerationException(n.linha, "literal não suportado: " + n.lexema);
        }
        return null;
    }

    @Override public Void visitBin(Bin n) {
        if (n.operador.equals("&&") || n.operador.equals("||")) {
            Label shortResult = new Label();
            Label end = new Label();
            n.esquerda.accept(this);
            emitter.emitJump("JUMPIF", n.operador.equals("&&") ? 0 : 1, shortResult);
            n.direita.accept(this);
            emitter.emitJump("JUMP", null, end);
            emitter.place(shortResult);
            emitter.emit(n.operador.equals("&&") ? "LOADL 0" : "LOADL 1");
            emitter.place(end);
            return null;
        }
        n.esquerda.accept(this);
        n.direita.accept(this);
        if (n.operador.equals("==") || n.operador.equals("!=")) emitter.emit("LOADL 1");
        callPrimitive(primitive(n.operador));
        return null;
    }

    @Override public Void visitUnaria(Unaria n) {
        n.operando.accept(this);
        if (n.operador.equals("-")) callPrimitive("neg");
        else if (n.operador.equals("!")) callPrimitive("not");
        return null;
    }

    @Override public Void visitChamada(Chamada n) {
        Symbol function = n.funcao.decl;
        if (function == null) throw new IllegalStateException("chamada sem declaração associada: " + n.funcao.nome);
        if (function.intrinseca == Symbol.Intrinseca.PRINT) {
            emitPrint(n);
            return null;
        }
        if (function.intrinseca == Symbol.Intrinseca.READ) {
            emitRead(n);
            return null;
        }
        for (Expr argument : n.argumentos) argument.accept(this);
        Symbol parent = routineParents.get(function);
        int parentLevel = parent == null ? 0 : routineLevels.getOrDefault(parent, 0);
        int delta = currentLevel - parentLevel;
        String staticLink = parent == null ? "SB" : delta <= 0 ? "LB" : "L" + delta;
        Label entry = entries.get(function);
        if (entry == null) throw new IllegalStateException("função sem rótulo de entrada: " + function.name);
        int address = entry.address;
        if (address < 0) {
            // User routines are emitted before main; recursive/nested entry labels are placed in their body.
            address = 0;
        }
        emitter.emit("CALL(" + staticLink + ") " + address + "[CB]");
        return null;
    }

    private void emitPrint(Chamada c) {
        Expr value = c.argumentos.get(0);
        TipoValor type = value.tipoCalculado;
        if (type == TipoValor.STRING) {
            if (!(value instanceof Literal) || !"string".equals(((Literal) value).tipo))
                throw new GenerationException(value.linha, "print de string aceita apenas literal nesta versão da TAM");
            String string = ((Literal) value).lexema;
            for (int i = 0; i < string.length(); i++) {
                emitter.emit("LOADL " + (int) string.charAt(i));
                callPrimitive("put");
            }
            callPrimitive("puteol");
            return;
        }
        requireWordType(type, value.linha);
        value.accept(this);
        callPrimitive(type == TipoValor.CHAR ? "put" : "putint");
        callPrimitive("puteol");
    }

    private void emitRead(Chamada c) {
        Expr value = c.argumentos.get(0);
        if (!(value instanceof Id)) throw new GenerationException(value.linha, "read exige uma variável");
        Id id = (Id) value;
        TipoValor type = id.decl == null ? TipoValor.ERRO : id.decl.tipoValor;
        requireWordType(type, id.linha);
        emitter.emit("LOADA " + address(id.decl));
        callPrimitive(type == TipoValor.CHAR ? "get" : "getint");
    }

    private static int parseInteger(String lexeme, int line) {
        try { return Integer.parseInt(lexeme); }
        catch (NumberFormatException e) { throw new GenerationException(line, "literal inteiro fora do intervalo TAM: " + lexeme); }
    }

    private static int charValue(String lexeme, int line) {
        if (lexeme.length() < 3) throw new GenerationException(line, "literal char inválido");
        return lexeme.charAt(1);
    }

    private static void requireWordType(TipoValor type, int line) {
        if (type == TipoValor.INT || type == TipoValor.BOOL || type == TipoValor.CHAR) return;
        if (type == TipoValor.DOUBLE)
            throw new GenerationException(line, "double não tem representação definida na TAM deste projeto");
        if (type == TipoValor.STRING)
            throw new GenerationException(line, "string só é suportada como literal direto de print");
        throw new GenerationException(line, "tipo não suportado pelo gerador: " + type);
    }
}
