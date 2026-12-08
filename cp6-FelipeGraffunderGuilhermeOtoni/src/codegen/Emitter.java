package codegen;

import java.util.ArrayList;
import java.util.List;

/** Monta a listagem textual de instruções TAM e resolve rótulos pendentes. */
final class Emitter {
    private static final class Instruction {
        final String text;
        final Label target;
        Instruction(String text, Label target) { this.text = text; this.target = target; }
    }

    private final List<Instruction> code = new ArrayList<>();

    int emit(String text) {
        code.add(new Instruction(text, null));
        return code.size() - 1;
    }

    void emitJump(String opcode, Integer condition, Label label) {
        String prefix = condition == null ? opcode + " " : opcode + "(" + condition + ") ";
        code.add(new Instruction(prefix, label));
        int at = code.size() - 1;
        if (label.address < 0) label.pending.add(at);
    }

    void place(Label label) {
        if (label.address >= 0) throw new IllegalStateException("rótulo colocado duas vezes");
        label.address = code.size();
        for (int patch : label.pending) {
            int at = patch < 0 ? -patch - 1 : patch;
            Instruction old = code.get(at);
            code.set(at, new Instruction(old.text + label.address + "[CB]", null));
        }
        label.pending.clear();
    }

    String listing() {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < code.size(); i++) {
            Instruction instruction = code.get(i);
            if (instruction.target != null) {
                if (instruction.target.address < 0) throw new IllegalStateException("rótulo não resolvido");
                out.append(String.format("%04d  %s%d[CB]%n", i, instruction.text, instruction.target.address));
            } else {
                out.append(String.format("%04d  %s%n", i, instruction.text));
            }
        }
        return out.toString();
    }
}
