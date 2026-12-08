# CP5 — Escopos e vínculos

Felipe Canabarro e Guilherme Otoni

## Representação dos escopos

O programa abaixo está em `test/programas/sombreamento.txt`. A numeração faz parte apenas do desenho.

```text
 1  int x = 1;
 2  int soma(int p) {
 3      int total = x + p;
 4      {
 5          int x = p;
 6          {
 7              int ajuste = x;
 8              total = total + ajuste;
 9          }
10          total = total + x;
11      }
12      return total + x;
13  }
14  x = soma(x);
```

A coluna do ambiente mostra a pilha do escopo mais interno ao global, separados por `::`. Em `x@5`, o número é a linha da declaração de `x`. Quando um nome aparece em dois mapas, a primeira ocorrência na pilha é a ligação visível. Na linha 2, o nome da função entra no global antes de abrir seu escopo e declarar o parâmetro. No CP5, nas linhas 3, 5 e 7, o inicializador é visitado antes de inserir o novo nome. O exemplo não usa a própria variável no inicializador e os vínculos do desenho permanecem os mesmos.

| Ponto | Ambiente após o ponto | Usos, na ordem do texto |
| --- | --- | --- |
| Início | `{}` | |
| 1. Declaração de `x` | `{x@1}` | |
| 2. Declaração de `soma` | `{x@1, soma@2}` | |
| 2. Entrada na função | `{} :: {x@1, soma@2}` | |
| 2. Declaração de `p` | `{p@2} :: {x@1, soma@2}` | |
| 3. Declaração de `total` | `{p@2, total@3} :: {x@1, soma@2}` | `x@1`, `p@2` |
| 4. Abertura do bloco | `{} :: {p@2, total@3} :: {x@1, soma@2}` | |
| 5. Declaração do `x` interno | `{x@5} :: {p@2, total@3} :: {x@1, soma@2}` | `p@2` |
| 6. Abertura do bloco interno | `{} :: {x@5} :: {p@2, total@3} :: {x@1, soma@2}` | |
| 7. Declaração de `ajuste` | `{ajuste@7} :: {x@5} :: {p@2, total@3} :: {x@1, soma@2}` | `x@5` |
| 8. Atribuição | `{ajuste@7} :: {x@5} :: {p@2, total@3} :: {x@1, soma@2}` | `total@3`, `total@3`, `ajuste@7` |
| 9. Fechamento do bloco interno | `{x@5} :: {p@2, total@3} :: {x@1, soma@2}` | |
| 10. Atribuição | `{x@5} :: {p@2, total@3} :: {x@1, soma@2}` | `total@3`, `total@3`, `x@5` |
| 11. Fechamento do bloco externo | `{p@2, total@3} :: {x@1, soma@2}` | |
| 12. Retorno | `{p@2, total@3} :: {x@1, soma@2}` | `total@3`, `x@1` |
| 13. Saída da função | `{x@1, soma@2}` | |
| 14. Atribuição | `{x@1, soma@2}` | `x@1`, `soma@2`, `x@1` |
| Fim do programa | Pilha vazia | |

A linha 10 ainda vê o `x@5` porque só o bloco de `ajuste` foi fechado. A linha 12 volta a encontrar `x@1`. A previsão de todos os vínculos está em `test/esperado/identificacao-sombreamento.txt`.

## Campos de Symbol

| Campo | Informação e fase que usa o campo |
| --- | --- |
| `name` | Nome usado como chave pela tabela na identificação e exibido no relatório de vínculos. |
| `kind` | Categoria `VAR`, `PARAM`, `PROC` ou `FUNC`. O verificador usa a categoria para distinguir variável, parâmetro, função e procedimento. |
| `decl` | Referência ao nó original de declaração. A identificação lê sua linha em diagnósticos. Fases posteriores podem consultar o tipo escrito e a lista de parâmetros nos nós que oferecem esses dados. |
| `level` | Profundidade do escopo na declaração. A identificação registra `table.level()` na criação, com global no nível 0. A geração de código poderá usar o nível junto com a informação de armazenamento. |
| `type` | Tipo escrito (`ast.Tipo`) das variáveis e parâmetros, preenchido na identificação do CP5. `tipoValor` guarda o tipo semântico; `assinatura` guarda a lista de parâmetros e o retorno de funções/procedimentos. |
| `offset` | Campo `Integer` inicialmente nulo. A etapa de alocação poderá registrar o deslocamento em bytes, inclusive zero, sem confundi-lo com a ausência de valor. |

A gramática permite declarar variáveis, parâmetros simples, funções e procedimentos, inclusive dentro de blocos. Não há constantes, passagem por referência ou `break`. A identificação do CP5 instala `print` e `read` no escopo global como procedimentos intrínsecos, cada um com um argumento. Eles podem ser sombreados em blocos internos, seguindo a regra comum de nomes.

## Tabela de símbolos

A pilha de mapas dá a cada escopo seu próprio mapa. A busca percorre a pilha do topo à base. Fechar um bloco remove seu mapa inteiro, o que volta a expor as ligações externas sombreadas. Essa representação acompanha o desenho acima e não exige um registro de inserções para desfazer.

A tabela nasce vazia, com nível `-1`. O Visitor abre o escopo global ao entrar no programa. Em pilha vazia, as consultas retornam `null` e `declare` e `closeScope` lançam `IllegalStateException` com mensagem explícita. Quando um nome já existe no mapa do topo, `declare` devolve `false` e mantém o símbolo original.

## Cinco decisões de projeto

| Decisão | Escolha e motivo | Alternativa descartada | Programa e resultado previsto |
| --- | --- | --- | --- |
| Sombreamento | Um escopo interno pode declarar um nome externo. Assim, a busca encontra a declaração mais próxima. Nomes repetidos no mesmo escopo geram erro e a primeira ligação continua visível. | Proibir toda repetição de um nome visível, o que impediria o uso de nomes locais iguais em níveis diferentes. | `sombreamento.txt` resolve os usos da linha 7 e 10 para `x@5` e o da linha 12 para `x@1`. `redeclaracao.txt` confirma a preservação de `a@1`. |
| Declaração antes do uso | As declarações entram na ordem do texto. No CP5 o inicializador é resolvido antes do novo nome. Se houver nome externo igual, ele é usado; se não houver, há erro de nome não declarado. | Registrar todos os nomes do bloco antecipadamente. Isso faria uma declaração posterior ocultar uma declaração externa antes da sua linha. | O teste de AST `conferirInicializador` em `TiposTest` distingue o vínculo externo da autoinicialização sem declaração anterior. A suíte histórica do CP4 preserva a regra anterior usando a API legada. |
| Recursão mútua | A recursão direta funciona porque a rotina é declarada antes da visita ao corpo. Recursão mútua entre funções declaradas separadamente falha na referência que aparece antes da declaração. Isso aplica a mesma regra de visibilidade a todos os nomes. | Pré-declarar as assinaturas em uma passada extra ou adicionar protótipos à gramática. | `recursao-mutua.txt` acusa `impar` na linha 2 e resolve `par@1` na linha 5. `procedimento-recursivo.txt` resolve a chamada interna para o próprio procedimento. |
| Parâmetros e corpo | Compartilham o primeiro escopo da rotina. Um nome repetido na lista ou no corpo inicial disputa a mesma ligação. Blocos dentro do corpo abrem escopos próprios. | Abrir um escopo extra para o corpo, o que permitiria sombrear um parâmetro logo no primeiro nível. | `parametros-corpo.txt` preserva `a@1` nas linhas 1 a 3 e permite `a@5` no bloco da linha 4. |
| Espaço de nomes | Variáveis, parâmetros, funções e procedimentos compartilham um espaço de nomes. Um nome tem uma ligação por escopo, independentemente da forma em que aparece no uso. | Manter mapas separados para valores e rotinas e escolher o mapa pela sintaxe do uso. | `espaco-de-nomes.txt` acusa a redeclaração de `f` na linha 2. A chamada da linha 3 liga-se a `f@1`. A validade da categoria na chamada pertence à checagem posterior. |

## Diagnósticos e recuperação

O Visitor acumula os diagnósticos na ordem do texto. Em uma declaração, usa a linha inicial do nó na AST. Em um uso, usa a linha do identificador.

```text
linha 2: 'a' já declarado neste escopo (linha 1)
linha 3: 'b' não declarado
```

Uma redeclaração rejeita o novo símbolo. Os filhos da declaração continuam sendo visitados para detectar erros independentes em inicializadores e corpos. Um uso não resolvido fica com `Id.decl == null`. Uma entrada com erro léxico ou sintático é rejeitada pelo parser antes da identificação.

Os arquivos de referência da identificação contêm os vínculos e os diagnósticos esperados para os programas de teste. A suíte compara essas referências com os resultados da análise, incluindo a categoria e o nível dos símbolos associados aos identificadores.
## APIs de identificação

`identificarParaTipos(programa)` é a identificação do CP5: prepara tipos e assinaturas, instala os intrínsecos e resolve o inicializador antes do novo nome. É usada no fluxo de compilação de `Main`, antes da verificação de tipos e da geração TAM.

`identificar(programa)` mantém o comportamento original do CP4 para executar sua suíte histórica sem alterar os oráculos. Essa API não prepara tipos e não deve ser passada ao verificador. As duas versões usam o mesmo Visitor e a mesma tabela. Não houve alteração nas pastas das entregas anteriores.
