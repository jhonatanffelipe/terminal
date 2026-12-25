# joker_custom.omp.json reproduzido em zsh puro: mesmas cores, ícones e ordem,
# sem abrir um processo novo a cada prompt. Usa a paleta do app, então acompanha o
# tema escolhido (a cor 17 é reservada: vale sempre a cor de fundo do tema).
setopt prompt_subst
typeset -g _jk_git= _jk_node= _jk_node_bin=

_jk_seg() { # cor-anterior cor texto
  _jk_out+="%K{$2}%F{$1}"$'\ue0b0'"%F{17}$3"
}

_jk_precmd() {
  local d=$PWD b= l up= ah= bh= oid=
  while [[ -n $d && ! -e $d/.git ]]; do d=${d%/*}; done
  if [[ -n $d ]] && (( $+commands[git] )); then
    for l in "${(@f)$(git status --porcelain=v2 --branch -uno 2>/dev/null)}"; do
      case $l in
        '# branch.head '*) b=${l#\# branch.head } ;;
        '# branch.oid '*) oid=${l#\# branch.oid } ;;
        '# branch.upstream '*) up=1 ;;
        '# branch.ab '*) ah=${${l#\# branch.ab +}%% *}; bh=${l##*-} ;;
        '#'*) ;;
        *) break ;;
      esac
    done
    [[ $b == '(detached)' ]] && b=${oid[1,7]}
  fi
  typeset -g _jk_out="%F{4}"$'\ue0b6'"%K{4}%F{17} %n "
  _jk_seg 4 5 " "$'\uf07b'" %1~ "
  local last=5
  if [[ -n $b ]]; then
    local s=
    if [[ -n $up && -n $ah ]]; then
      (( ah )) && s+=" ↑$ah"; (( bh )) && s+=" ↓$bh"
      [[ -z $s ]] && s=" ≡"
    fi
    _jk_seg $last 2 " "$'\ue0a0'" ${b//\%/%%}$s "; last=2
  fi
  if (( $+commands[node] )); then
    [[ $_jk_node_bin != $commands[node] ]] && { _jk_node_bin=$commands[node]; _jk_node=${$(node --version 2>/dev/null)#v}; }
    [[ -n $_jk_node ]] && { _jk_seg $last 6 " "$'\ue718'" $_jk_node "; last=6; }
  fi
  _jk_out+="%k%F{$last}"$'\ue0b0'"%f "
  # O texto vai pronto para o PROMPT; o nome da branch não é reexpandido.
  PROMPT='${_jk_out_e}'; typeset -g _jk_out_e=$_jk_out
}
autoload -Uz add-zsh-hook
add-zsh-hook precmd _jk_precmd
PROMPT='${_jk_out_e}' RPROMPT=
