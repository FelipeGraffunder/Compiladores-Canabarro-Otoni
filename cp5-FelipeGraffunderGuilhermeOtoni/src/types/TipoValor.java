package types;

public enum TipoValor {
    INT("int"), DOUBLE("double"), BOOL("bool"), CHAR("char"), STRING("string"),
    VOID("void"), FUNCAO("função"), ERRO("erro");

    private final String nome;
    TipoValor(String nome) { this.nome = nome; }
    public boolean numerico() { return this == INT || this == DOUBLE; }
    public boolean valor() { return this != VOID && this != FUNCAO && this != ERRO; }
    public static TipoValor de(String nome) {
        for (TipoValor t : values()) if (t.nome.equals(nome)) return t;
        return ERRO;
    }
    @Override public String toString() { return nome; }
}
