# CP4 — Tabela de símbolos e identificação

Felipe Canabarro e Guilherme Otoni

O projeto realiza a análise de identificação, ligando cada uso de um nome à sua declaração. Esse vínculo é armazenado no campo `Id.decl`.

A identificação verifica as regras de declaração e visibilidade dos nomes na AST produzida pelo parser. A checagem de tipos não está implementada.

## Executar os testes

É necessário ter o JDK 11 ou superior instalado.

Na pasta do projeto, execute:

Windows:

```text
.\testar.bat
```

Linux e macOS:

```text
sh testar.sh
```

O arquivo `testar.sh` deve estar salvo com quebras de linha LF.

Se precisar escolher a instalação do JDK, configure a variável `JAVA_HOME` antes de executar o script.

Os scripts compilam as classes em `build/` e executam:

- `ParserTest`: reconhecimento sintático e recuperação de erros;
- `AstTest`: construção da AST, impressão e reimpressão;
- `SymbolTableTest`: operações da tabela de símbolos;
- `IdentificacaoTest`: vínculos dos identificadores e diagnósticos de escopo.

## Analisar um programa

Após a compilação, execute:

```text
java -cp build Main test/programas/sombreamento.txt --identificar
```

Quando não há erros de identificação, o comando lista os vínculos na ordem dos usos. Cada linha informa o nome, a linha da declaração, a categoria do símbolo e o nível do escopo.

Quando há erros de identificação, o comando imprime os diagnósticos na saída de erros e encerra com código 1. Nesse caso, a listagem de vínculos não é exibida.

Erros léxicos ou sintáticos também encerram a execução com código 1, antes da identificação. Falhas de leitura do arquivo retornam código 2.

Outros modos de execução:

```text
java -cp build Main test/programas/sombreamento.txt
java -cp build Main test/programas/sombreamento.txt --fonte
```

O modo padrão imprime a estrutura da AST. A opção `--fonte` reimprime o programa na sintaxe da linguagem. Esses dois modos não executam a identificação.

A classe `ParserMain` aceita os mesmos argumentos de `Main`.

## Uso da identificação em Java

Após confirmar que `resultadoParse.aceito()` retorna `true`, chame:

```java
Identificacao.Resultado resultado =
        Identificacao.identificar(resultadoParse.arvore);
```

O resultado contém:

- `erros`: diagnósticos de identificação na ordem do texto;
- `usos`: nós `Id` visitados na ordem do texto.

Cada identificador resolvido conserva uma referência ao seu `Symbol`, mesmo depois do fechamento do escopo. Identificadores não declarados ficam com `Id.decl == null`.

## Organização dos arquivos

| Caminho | Conteúdo |
| --- | --- |
| `gramatica-first-follow.md` | Gramática, conjuntos FIRST/FOLLOW e verificação LL(1). |
| `ast-design.md` | Hierarquia de nós, mapeamento da gramática e operações sobre a AST. |
| `escopo-design.md` | Representação dos escopos, campos dos símbolos, decisões de identificação e diagnósticos. |
| `src/ast/` | Classes dos nós da AST. |
| `src/symbols/` | Interface da tabela, implementação com pilha de mapas e representação dos símbolos. |
| `src/visitor/` | Impressora, reimpressora e identificação. |
| `test/programas/` | Programas usados para verificar as regras de escopo. |
| `test/esperado/identificacao-*.txt` | Vínculos e diagnósticos esperados nos testes de identificação. O marcador `?` indica um uso sem vínculo. |
| `test/entradas/` e demais arquivos em `test/esperado/` | Entradas e árvores de referência dos testes do parser e da AST. |

Nos testes de identificação, as referências incluem os vínculos dos usos, seguidos pelos diagnósticos. Esse formato é usado pela suíte de testes; a execução de `Main --identificar` apresenta somente os diagnósticos quando encontra erros.