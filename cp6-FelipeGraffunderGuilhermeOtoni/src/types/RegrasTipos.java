package types;

import static types.TipoValor.*;

public final class RegrasTipos {
    private RegrasTipos() {}
    public static boolean atribuivel(TipoValor destino, TipoValor origem) {
        return destino == ERRO || origem == ERRO || destino == origem
                || destino == DOUBLE && origem == INT;
    }
    public static TipoValor binario(String op, TipoValor a, TipoValor b) {
        if (a == ERRO || b == ERRO) return ERRO;
        if (op.equals("+") || op.equals("-") || op.equals("*") || op.equals("/")) {
            if (a.numerico() && b.numerico()) return a == DOUBLE || b == DOUBLE ? DOUBLE : INT;
        } else if (op.equals("%")) {
            if (a == INT && b == INT) return INT;
        } else if (op.equals("<") || op.equals("<=") || op.equals(">") || op.equals(">=")) {
            if (a.numerico() && b.numerico() || a == CHAR && b == CHAR) return BOOL;
        } else if (op.equals("==") || op.equals("!=")) {
            if (a.valor() && a == b || a.numerico() && b.numerico()) return BOOL;
        } else if (op.equals("&&") || op.equals("||")) {
            if (a == BOOL && b == BOOL) return BOOL;
        }
        return ERRO;
    }
    public static TipoValor unario(String op, TipoValor a) {
        if (a == ERRO) return ERRO;
        if (op.equals("!") && a == BOOL) return BOOL;
        if ((op.equals("+") || op.equals("-")) && a.numerico()) return a;
        return ERRO;
    }
}
