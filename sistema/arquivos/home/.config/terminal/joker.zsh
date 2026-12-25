# joker_custom.omp.json reproduzido em zsh puro: mesmas cores, ícones e ordem,
# sem abrir um processo novo a cada prompt.
setopt prompt_subst
typeset -g _jk_git= _jk_node= _jk_node_bin=

_jk_seg() { # cor-anterior cor texto
  _jk_out+="%K{$2}%F{$1}"$'\ue0b0'"%F{#282a36}$3"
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
  typeset -g _jk_out="%F{#bd93f9}"$'\ue0b6'"%K{#bd93f9}%F{#282a36} %n "
  _jk_seg '#bd93f9' '#ff79c6' " "$'\uf07b'" %1~ "
  local last='#ff79c6'
  if [[ -n $b ]]; then
    local s=
    if [[ -n $up && -n $ah ]]; then
      (( ah )) && s+=" ↑$ah"; (( bh )) && s+=" ↓$bh"
      [[ -z $s ]] && s=" ≡"
    fi
    _jk_seg $last '#50fa7b' " "$'\ue0a0'" ${b//\%/%%}$s "; last='#50fa7b'
  fi
  if (( $+commands[node] )); then
    [[ $_jk_node_bin != $commands[node] ]] && { _jk_node_bin=$commands[node]; _jk_node=${$(node --version 2>/dev/null)#v}; }
    [[ -n $_jk_node ]] && { _jk_seg $last '#8be9fd' " "$'\ue718'" $_jk_node "; last='#8be9fd'; }
  fi
  _jk_out+="%k%F{$last}"$'\ue0b0'"%f "
  # O texto vai pronto para o PROMPT; o nome da branch não é reexpandido.
  PROMPT='${_jk_out_e}'; typeset -g _jk_out_e=$_jk_out
}
autoload -Uz add-zsh-hook
add-zsh-hook precmd _jk_precmd
PROMPT='${_jk_out_e}' RPROMPT=
