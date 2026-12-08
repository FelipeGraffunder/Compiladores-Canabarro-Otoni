package ast;
public abstract class Expr extends Node {
    public types.TipoValor tipoCalculado;
    protected Expr(int linha,int coluna) { super(linha,coluna); }
}
