package types;

public final class Diagnostico {
    public final int linha;
    public final int coluna;
    public final boolean aviso;
    public final String mensagem;
    public Diagnostico(int linha, int coluna, boolean aviso, String mensagem) {
        this.linha = linha;
        this.coluna = coluna;
        this.aviso = aviso;
        this.mensagem = mensagem;
    }
    @Override public String toString() {
        return "linha " + linha + ": " + (aviso ? "aviso: " : "") + mensagem;
    }
}
