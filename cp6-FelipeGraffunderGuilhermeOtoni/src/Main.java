import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import visitor.Identificacao;
import visitor.VerificadorTipos;
import codegen.CodeGen;
import codegen.GenerationException;

public final class Main {
    public static void main(String[] args) {
        if (args.length < 1 || args.length > 2 || args[0].startsWith("--")
                || (args.length == 2 && args[1].startsWith("--"))) {
            System.err.println("Uso: java -cp build Main arquivo [saida.tam]");
            System.exit(2);
            return;
        }
        try {
            String fonte = Files.readString(Path.of(args[0]), StandardCharsets.UTF_8);
            ResultadoParse resultado = new Parser(new Scanner(fonte)).parse();
            if (!resultado.aceito()) {
                resultado.erros.forEach(System.err::println);
                System.exit(1);
                return;
            }

            Identificacao.Resultado nomes = Identificacao.identificarParaTipos(resultado.arvore);
            VerificadorTipos.Resultado tipos = VerificadorTipos.verificar(resultado.arvore, nomes);
            if (!tipos.diagnosticos.isEmpty()) System.err.print(tipos.saida());
            if (!tipos.aceito()) {
                System.exit(1);
                return;
            }

            String tam = CodeGen.gerar(resultado.arvore, nomes);
            if (args.length == 2) {
                Path destino = Path.of(args[1]);
                if (destino.getParent() != null) Files.createDirectories(destino.getParent());
                Files.writeString(destino, tam, StandardCharsets.UTF_8);
            } else {
                System.out.print(tam);
            }
        } catch (GenerationException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        } catch (IOException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        }
    }
}
