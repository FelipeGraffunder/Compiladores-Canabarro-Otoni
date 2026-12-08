package types;

import java.util.List;
import java.util.stream.Collectors;

public final class Assinatura {
    public final List<TipoValor> parametros;
    public final TipoValor retorno;
    public Assinatura(List<TipoValor> parametros, TipoValor retorno) {
        this.parametros = List.copyOf(parametros);
        this.retorno = retorno;
    }
    @Override public String toString() {
        return "(" + parametros.stream().map(Object::toString).collect(Collectors.joining(", "))
                + ") -> " + retorno;
    }
}
