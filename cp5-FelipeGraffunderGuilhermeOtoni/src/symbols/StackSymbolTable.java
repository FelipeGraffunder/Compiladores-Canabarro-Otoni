package symbols;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

public final class StackSymbolTable implements SymbolTable {
    private final Deque<Map<String, Symbol>> scopes = new ArrayDeque<>();

    @Override
    public void openScope() {
        scopes.push(new HashMap<>());
    }

    @Override
    public void closeScope() {
        if (scopes.isEmpty()) {
            throw new IllegalStateException("Não há escopo aberto para fechar");
        }
        scopes.pop();
    }

    @Override
    public boolean declare(Symbol s) {
        Map<String, Symbol> local = scopes.peek();
        if (local == null) {
            throw new IllegalStateException("Abra um escopo antes de declarar um símbolo");
        }
        return local.putIfAbsent(s.name, s) == null;
    }

    @Override
    public Symbol lookupLocal(String name) {
        Map<String, Symbol> local = scopes.peek();
        return local == null ? null : local.get(name);
    }

    @Override
    public Symbol lookup(String name) {
        for (Map<String, Symbol> scope : scopes) {
            Symbol symbol = scope.get(name);
            if (symbol != null) {
                return symbol;
            }
        }
        return null;
    }

    @Override
    public int level() {
        return scopes.size() - 1;
    }
}
