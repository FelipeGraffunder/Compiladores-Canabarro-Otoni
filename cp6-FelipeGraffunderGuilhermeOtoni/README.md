# CP6 - Compilador com geração e execução de código TAM

Felipe Canabarro e Guilherme Otoni

## Requisitos

- JDK 11 ou superior. O JDK 26 também funciona.
- `lib/Triangle-2.1.jar`, já incluído nesta pasta. Ele contém o interpretador TAM 2.1.

No PowerShell, aponte `JAVA_HOME` para o JDK instalado e compile:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.1' # ajuste se necessário
.\compilar.bat
```

## Compilar uma fonte

Há um único fluxo: análise léxica e sintática, identificação de nomes, verificação de tipos e geração TAM. Sem caminho de saída, a listagem TAM é impressa no terminal:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -cp build Main programas/cp6-funcao-main.txt
```

Para salvar, informe o arquivo de saída como segundo argumento. Erros léxicos, sintáticos e semânticos continuam sendo exibidos em stderr e impedem a geração; avisos também aparecem em stderr, mas permitem gerar. Assim, stdout contém apenas TAM. Códigos de saída: 0 para sucesso, 1 para erro de análise/geração e 2 para uso incorreto ou falha de leitura/gravação.

Para executar as suítes existentes, use `.\testar.bat`. Em Linux/macOS, use `sh compilar.sh`, `java -cp build Main programas/cp6-funcao-main.txt [saida.tam]` (substitua ou omita o argumento opcional) e `sh testar.sh`.

## Gerar e executar TAM

O gerador só produz código quando análises léxica e sintática, identificação e tipos passam. Para gerar, montar e executar o exemplo que chama uma função:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -cp build Main programas/cp6-funcao-main.txt test/gerado/cp6-funcao-main.tam
.\montar.bat test/gerado/cp6-funcao-main.tam test/gerado/cp6-funcao-main.obj
& "$env:JAVA_HOME\bin\java.exe" -cp "lib\Triangle-2.1.jar" TAM.Interpreter test/gerado/cp6-funcao-main.obj
```

O resultado esperado é `13`. Para o teste de variáveis, use `cp6-variaveis-main` no lugar de `cp6-funcao-main`; o resultado esperado é `6`. Para inspecionar o objeto, execute `& "$env:JAVA_HOME\bin\java.exe" -cp lib\Triangle-2.1.jar TAM.Disassembler test/gerado/cp6-funcao-main.obj`.

`Main arquivo [saida.tam]` cria uma listagem textual numerada. `montar.bat` usa o `Assembler` do projeto para convertê-la ao formato binário lido pelo interpretador Triangle. As operações cobertas incluem `LOAD`, `LOADL`, `STORE`, `PUSH`, `POP`, `CALL`, `RETURN`, `JUMP`, `JUMPIF` e `HALT`, além das primitivas TAM usadas pelo gerador.

`int`, `bool` e `char` ocupam uma palavra. Strings são aceitas apenas como literal direto em `print`. Variáveis/expressões `string` e `double` não são geradas, pois o projeto não definiu uma representação TAM para esses casos.

## Programas de apresentação

Para conferir os diagnósticos, execute cada entrada pelo mesmo fluxo:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -cp build Main programas/cp6-erro-lexico.txt
& "$env:JAVA_HOME\bin\java.exe" -cp build Main programas/cp6-erro-sintatico.txt
& "$env:JAVA_HOME\bin\java.exe" -cp build Main programas/cp6-erro-semantico.txt
```

Em `programas/cp6-*.txt` estão os três casos inválidos (erro léxico, sintático e semântico), um programa com variáveis e `main`, e outro com função chamada por `main`.
