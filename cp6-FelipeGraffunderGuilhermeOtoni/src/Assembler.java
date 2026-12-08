import TAM.Instruction;
import TAM.Machine;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converte a listagem produzida pelo CP6 para o formato objeto do TAM 2.1. */
public final class Assembler {
    private static final Pattern LINE = Pattern.compile("^\\s*\\d+\\s+(.+?)\\s*$");
    private static final Pattern MEMORY = Pattern.compile("(-?\\d+)\\[([A-Z0-9]+)]");
    private static final Pattern OPERAND = Pattern.compile("([A-Z]+)(?:\\(([^)]+)\\))?(?:\\s+(.+))?");

    private Assembler() {}

    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Uso: java Assembler <listagem.tam> <objeto.tam>");
            System.exit(2);
        }
        try {
            montar(Path.of(args[0]), Path.of(args[1]));
        } catch (Exception e) {
            System.err.println("Erro ao montar TAM: " + e.getMessage());
            System.exit(1);
        }
    }

    static void montar(Path source, Path target) throws IOException {
        List<Instruction> code = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.trim().isEmpty()) continue;
                Matcher row = LINE.matcher(line);
                if (!row.matches()) throw new IOException("linha " + lineNumber + ": formato inválido");
                code.add(parse(row.group(1), lineNumber));
            }
        }
        if (code.isEmpty()) throw new IOException("a listagem está vazia");
        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(target))) {
            for (Instruction instruction : code) instruction.write(out);
        }
    }

    private static Instruction parse(String text, int line) throws IOException {
        Matcher m = OPERAND.matcher(text.trim());
        if (!m.matches()) throw error(line, "instrução não reconhecida: " + text);
        String op = m.group(1);
        String first = m.group(2) == null ? "" : m.group(2).trim();
        String arg = m.group(3) == null ? "" : m.group(3).trim();
        Instruction i = new Instruction();
        switch (op) {
            case "LOAD": case "STORE": {
                Matcher mem = MEMORY.matcher(arg);
                if (!mem.matches()) throw error(line, "endereço inválido: " + arg);
                i.op = op.equals("LOAD") ? Machine.LOADop : Machine.STOREop;
                i.n = number(first, line); i.d = number(mem.group(1), line); i.r = register(mem.group(2), line);
                break;
            }
            case "LOADL":
                i.op = Machine.LOADLop; i.d = number(arg, line); break;
            case "PUSH":
                i.op = Machine.PUSHop; i.d = number(arg, line); break;
            case "POP":
                i.op = Machine.POPop; i.n = number(first, line); i.d = number(arg, line); break;
            case "CALL": {
                i.op = Machine.CALLop;
                if (first.isEmpty()) {
                    Matcher primitive = Pattern.compile("([a-z]+)\\[PB]", Pattern.CASE_INSENSITIVE).matcher(arg);
                    if (!primitive.matches()) throw error(line, "destino de CALL inválido: " + arg);
                    i.n = Machine.SBr;
                    i.r = Machine.PBr;
                    i.d = primitiveDisplacement(primitive.group(1), line);
                } else {
                    Matcher mem = MEMORY.matcher(arg);
                    if (!mem.matches()) throw error(line, "destino de CALL inválido: " + arg);
                    i.n = register(first, line); i.d = number(mem.group(1), line); i.r = register(mem.group(2), line);
                }
                break;
            }
            case "RETURN":
                i.op = Machine.RETURNop; i.n = number(first, line); i.d = number(arg, line); break;
            case "JUMP": {
                Matcher mem = MEMORY.matcher(arg);
                if (!mem.matches()) throw error(line, "destino de JUMP inválido: " + arg);
                i.op = Machine.JUMPop; i.d = number(mem.group(1), line); i.r = register(mem.group(2), line); break;
            }
            case "JUMPIF": {
                Matcher mem = MEMORY.matcher(arg);
                if (!mem.matches()) throw error(line, "destino de JUMPIF inválido: " + arg);
                i.op = Machine.JUMPIFop; i.n = number(first, line); i.d = number(mem.group(1), line); i.r = register(mem.group(2), line); break;
            }
            case "HALT": i.op = Machine.HALTop; break;
            default: throw error(line, "operação não suportada: " + op);
        }
        return i;
    }

    private static int register(String name, int line) throws IOException {
        switch (name) {
            case "CB": return Machine.CB; case "CT": return Machine.CTr;
            case "PB": return Machine.PBr;
            case "PT": return Machine.PTr; case "SB": return Machine.SBr;
            case "ST": return Machine.STr; case "HB": return Machine.HBr;
            case "HT": return Machine.HTr; case "LB": return Machine.LBr;
            case "L1": return Machine.L1r; case "L2": return Machine.L2r;
            case "L3": return Machine.L3r; case "L4": return Machine.L4r;
            case "L5": return Machine.L5r; case "L6": return Machine.L6r;
            case "CP": return Machine.CPr;
            default: throw error(line, "registrador desconhecido: " + name);
        }
    }

    private static int primitiveDisplacement(String name, int line) throws IOException {
        switch (name.toLowerCase()) {
            case "id": return Machine.idDisplacement; case "not": return Machine.notDisplacement;
            case "and": return Machine.andDisplacement; case "or": return Machine.orDisplacement;
            case "succ": return Machine.succDisplacement; case "pred": return Machine.predDisplacement;
            case "neg": return Machine.negDisplacement; case "add": return Machine.addDisplacement;
            case "sub": return Machine.subDisplacement; case "mult": return Machine.multDisplacement;
            case "div": return Machine.divDisplacement; case "mod": return Machine.modDisplacement;
            case "lt": return Machine.ltDisplacement; case "le": return Machine.leDisplacement;
            case "ge": return Machine.geDisplacement; case "gt": return Machine.gtDisplacement;
            case "eq": return Machine.eqDisplacement; case "ne": return Machine.neDisplacement;
            case "eol": return Machine.eolDisplacement; case "eof": return Machine.eofDisplacement;
            case "get": return Machine.getDisplacement; case "put": return Machine.putDisplacement;
            case "geteol": return Machine.geteolDisplacement; case "puteol": return Machine.puteolDisplacement;
            case "getint": return Machine.getintDisplacement; case "putint": return Machine.putintDisplacement;
            case "new": return Machine.newDisplacement; case "dispose": return Machine.disposeDisplacement;
            default: throw error(line, "primitiva TAM desconhecida: " + name);
        }
    }

    private static int number(String value, int line) throws IOException {
        try { return Integer.parseInt(value.trim()); }
        catch (NumberFormatException e) { throw error(line, "número inválido: " + value); }
    }

    private static IOException error(int line, String message) {
        return new IOException("linha " + line + ": " + message);
    }
}
