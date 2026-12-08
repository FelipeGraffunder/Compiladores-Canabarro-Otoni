package codegen;

/** Erro reportável da etapa de geração, com linha da fonte. */
public final class GenerationException extends RuntimeException {
    public final int line;
    public GenerationException(int line, String message) {
        super("Erro de geração em " + line + ": " + message);
        this.line = line;
    }
}
