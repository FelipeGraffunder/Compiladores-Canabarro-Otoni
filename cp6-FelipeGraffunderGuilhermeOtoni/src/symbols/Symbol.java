package symbols;

import ast.Node;
import ast.Tipo;

public final class Symbol {
    public enum Kind { VAR, PARAM, PROC, FUNC }

    public final String name;
    public final Kind kind;
    public final Node decl;
    public final int level;
    public Tipo type;
    public types.TipoValor tipoValor;
    public types.Assinatura assinatura;
    public enum Intrinseca { NENHUMA, PRINT, READ }
    public Intrinseca intrinseca = Intrinseca.NENHUMA;
    public Integer offset;

    public Symbol(String name, Kind kind, Node decl, int level) {
        this.name = name;
        this.kind = kind;
        this.decl = decl;
        this.level = level;
    }
}
