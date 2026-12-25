<p align="center"><img src="docs/icone.png" width="120" alt="Ícone do Terminal"></p>
<h1 align="center">Terminal</h1>
<p align="center">Um Ubuntu de verdade no tablet Android, com zsh, tema Drácula e autocomplete já configurados. Sem root.</p>

![Prompt com pasta, branch do Git e versão do Node](docs/prints/01-prompt.png)

## O que vem pronto

- **Ubuntu 24.04 ARM64** dentro do APK. `ls`, `cd`, `git`, `curl`, `ssh` e `apt install` funcionam como no PC.
- **Seis conjuntos de cores**, três escuros e três claros, escolhidos na primeira abertura. O padrão é o Drácula, com JetBrains Mono ou Fira Code, nas versões Nerd Font.
- **Sugestões do histórico em lista**, no estilo do PSReadLine: `↓` entra na lista e `→` aceita a sugestão cinza.
- **Menu do Tab**, para navegar pelas opções com as setas.
- **Seus arquivos do tablet**: as abas abrem em `/sdcard`, o mesmo lugar que o app Arquivos mostra. A pasta do Ubuntu (`~`) aparece no seletor de arquivos do Android como "Terminal".
- **Abas**, teclas extras (`Ctrl`, `Alt`, `Esc`, setas) e pinça para mudar a fonte.

| Histórico em lista | Menu do Tab |
|---|---|
| ![Lista de sugestões](docs/prints/02-historico.png) | ![Menu de opções](docs/prints/03-menu-tab.png) |

## Cores

![Seis conjuntos de cores](docs/prints/05-cores.png)

Troque pelo botão de paleta, com `Ctrl+Shift+P` ou pelo comando `cores`. Para aplicar direto: `cores dracula`, `nord`, `onedark`, `github`, `latte` ou `solarized`.

## Prompt

O prompt tem três temas. Troque com o comando `tema`:

| Comando | Visual |
|---|---|
| `tema joker` | O meu tema do PowerShell, reescrito em zsh puro (padrão) |
| `tema spaceship` | Spaceship |
| `tema ohmyposh` | Baixa o Oh My Posh oficial e usa o `joker_custom.omp.json` |

![Tema Spaceship](docs/prints/04-spaceship.png)

## Instalar

1. Baixe o [**Terminal.apk**](https://github.com/jhonatanffelipe/terminal/raw/download/Terminal.apk) (91 MB).
2. Abra o arquivo no tablet e permita a instalação de fontes desconhecidas.
3. Na primeira abertura, escolha seu nome e as cores e espere o Ubuntu ser preparado. Depois rode `sudo apt update`.

Requisitos: Android 8 ou superior, processador ARM64 e cerca de 1 GB livre.

Atalhos com teclado físico: `Ctrl+Shift+T` nova aba, `Ctrl+Shift+W` fecha, `Ctrl+Shift+V` cola, `Ctrl+Tab` alterna.

## Como funciona

```
MainActivity (abas, teclas, menu)
  └─ TerminalView / TerminalEmulator    emulador de terminal do Termux
       └─ libtermux.so                  cria o pseudo-terminal (C, JNI)
            └─ proot                    apresenta a pasta do app como a raiz "/"
                 └─ Ubuntu 24.04 → zsh
```

- O `targetSdk` é 28 de propósito: a partir do 29, o Android impede o app de executar programas que ele mesmo gravou, e o `apt install` deixaria de servir.
- O APK é gerado sem Gradle e sem NDK. A biblioteca JNI usa só `clang` e as estruturas do kernel.
- O cache do autocomplete é criado no build, o que evita refazê-lo na primeira abertura.

## Onde guardar os projetos

| Lugar | Aparece no app Arquivos | Use para |
|---|---|---|
| `/sdcard` (`cd`) | Sim | Documentos, código e repositórios Git |
| `~` (`cd ~`) | Pelo seletor de arquivos do Android | Projetos com `npm install` e programas compilados |

O armazenamento compartilhado do Android não aceita links simbólicos nem arquivos executáveis, e o `npm install` depende deles.

## Gerar o APK

Em um Ubuntu 24.04 x86_64, como root:

```bash
scripts/1-baixar.sh   # ferramentas e fontes
scripts/2-proot.sh    # proot estático para ARM64
scripts/3-ubuntu.sh   # sistema com zsh e plugins
scripts/4-apk.sh      # compila e assina
```

## Testes

A parte nativa foi testada em uma máquina virtual ARM64, como usuário comum e com bloqueios de chamadas de sistema parecidos com os do Android: abertura do zsh, `git commit`, instalação e remoção de pacotes e execução do Node. Os prints são renderizações da saída desse mesmo Ubuntu. A interface Android ainda não foi testada em um tablet.

## Tecnologias

Java (Android), C (JNI), zsh, Bash, proot, Ubuntu e QEMU.

## Créditos e licença

GPLv3, por causa do código do [Termux](https://github.com/termux/termux-app). Também usa [proot](https://github.com/termux/proot), [Oh My Zsh](https://github.com/ohmyzsh/ohmyzsh), [Spaceship](https://github.com/spaceship-prompt/spaceship-prompt), [Zinit](https://github.com/zdharma-continuum/zinit), [Nerd Fonts](https://github.com/ryanoasis/nerd-fonts) e as cores do [Dracula](https://draculatheme.com).
