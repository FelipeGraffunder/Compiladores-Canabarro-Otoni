import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import ast.Id;
import ast.Programa;
import symbols.Symbol;
import visitor.*;

public final class Main {
    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Uso: java -cp build Main arquivo [--tipos | --fonte | --identificar]");
            System.exit(2);
        }
        try {
            String fonte = Files.readString(Path.of(args[0]), StandardCharsets.UTF_8);
            ResultadoParse resultado = new Parser(new Scanner(fonte)).parse();
            if (!resultado.aceito()) {
                resultado.erros.forEach(System.err::println);
                System.exit(1);
            }
            String modo = args.length > 1 ? args[1] : "";
            if (modo.equals("--tipos")) {
                Identificacao.Resultado nomes = Identificacao.identificarParaTipos(resultado.arvore);
                VerificadorTipos.Resultado tipos = VerificadorTipos.verificar(resultado.arvore, nomes);
                if (!tipos.diagnosticos.isEmpty()) {
                    System.err.print(tipos.saida());
                } else {
                    System.out.print(tipos.saida());
                }
                if (!tipos.aceito()) System.exit(1);
            } else if (modo.equals("--identificar")) {
                identificar(resultado.arvore);
            } else if (modo.equals("--fonte")) {
                System.out.print(new Reimpressora().imprimir(resultado.arvore));
            } else {
                System.out.print(new Impressora().imprimir(resultado.arvore));
            }
        } catch (java.io.IOException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        }
    }

    private static void identificar(Programa arvore) {
        Identificacao.Resultado resultado = Identificacao.identificarParaTipos(arvore);
        if (!resultado.erros.isEmpty()) {
            resultado.erros.forEach(System.err::println);
            System.exit(1);
        }
        resultado.usos.forEach(uso -> System.out.println(descreverUso(uso)));
    }

    static String descreverUso(Id uso) {
        Symbol simbolo = uso.decl;
        String prefixo = "linha " + uso.linha + ": " + uso.nome + " -> ";
        if (simbolo == null) {
            return prefixo + "?";
        }
        return prefixo + simbolo.name + "@" + simbolo.decl.linha
                + " (" + simbolo.kind + ", nível " + simbolo.level + ")";
    }
}
