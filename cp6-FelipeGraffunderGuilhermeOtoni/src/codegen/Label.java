package codegen;

import java.util.ArrayList;
import java.util.List;

/** Rótulo simbólico com suporte a backpatching. */
final class Label {
    int address = -1;
    final List<Integer> pending = new ArrayList<>();
}
