# CP5 - Verificador de tipos

Felipe Canabarro e Guilherme Otoni

Requer JDK 11 ou superior. No PowerShell, dentro desta pasta:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.1'
.\compilar.bat
& "$env:JAVA_HOME\bin\java.exe" -cp build Main test/programas/cp5-valido.txt --tipos
```

Ajuste `JAVA_HOME` se o JDK estiver em outro local. Não é necessário rodar os testes para analisar um programa. Troque o caminho do `.txt` para conferir outra entrada.

Para executar todas as suítes:

```powershell
.\testar.bat
```

Em Linux/macOS, use `sh compilar.sh`, `java -cp build Main test/programas/cp5-valido.txt --tipos` e `sh testar.sh`. Os scripts `.sh` usam LF.

`--tipos` executa parser, identificação do CP5 e tipos. Sem diagnósticos, imprime `sem erros`. Erros/avisos aparecem com linha, nome ou operador e tipos quando aplicável. Avisos não rejeitam o programa. Códigos de saída: 0 para aceito, 1 para erro de análise e 2 para falha de leitura/uso. Não há geração de código nesta etapa.

`--identificar` lista vínculos usando as regras do CP5. `--fonte` reimprime o programa. Sem opção, mostra a AST, como nas entregas anteriores.

## Tipos e regras

`src/types/TipoValor.java` representa os tipos básicos, `void`, `erro` e o marcador de rotina. `Expr.tipoCalculado` guarda o resultado da verificação. `Symbol` guarda o tipo da variável ou a `Assinatura` com parâmetros e retorno. `src/types/RegrasTipos.java` contém a tabela de operadores e a compatibilidade. `src/visitor/VerificadorTipos.java` aplica as regras, acumula diagnósticos e verifica fluxo e inicialização.

As regras, a tabela e as 11 decisões estão na parte manuscrita, `tipos-a-mao.pdf`. Funções aninhadas são aceitas. `print(e);` e `read(x);` são procedimentos predefinidos de um argumento; `read` aceita variáveis/parâmetros `int`, `double` e `char`. O inicializador é identificado antes do novo nome, conforme o CP5.

## Testes 

Os 12 pares `test/programas/cp5-*.txt` e `test/esperado/cp5-*.txt` cobrem as decisões e os casos obrigatórios. `TiposTest` compara as saídas e testa todos os pares de tipos dos operadores diretamente na AST. As suítes anteriores continuam no projeto. `Identificacao.identificar(programa)` mantém a semântica histórica do CP4 para sua regressão; a API do CP5 é `identificarParaTipos(programa)`.

