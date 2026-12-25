# Sugestões do histórico em lista, como o PSReadLine
# (PredictionSource History + PredictionViewStyle ListView).
# ↓ entra na lista, ↑ volta, → aceita a sugestão cinza, Tab abre o menu.
: ${LISTVIEW_MAX:=5}
typeset -ga _lv_items=()
typeset -g _lv_last= _lv_orig= _lv_set=
typeset -gi _lv_idx=0 _lv_vis=0

_lv_search() {
  _lv_items=()
  local q=$1 h
  [[ -z ${q//[[:space:]]/} || $q == *$'\n'* ]] && return
  local -aU a b
  a=( ${(@M)history:#${(b)q}?*} )
  (( $#a < LISTVIEW_MAX && $#q > 1 )) && b=( ${(@M)history:#?*${(b)q}*} )
  for h in $a $b; do
    [[ $h == *$'\n'* || $h == $q ]] && continue
    (( ${_lv_items[(Ie)$h]} )) || _lv_items+=( "$h" )
    (( $#_lv_items >= LISTVIEW_MAX )) && break
  done
}
_lv_show() {
  if (( ! $#_lv_items )); then (( _lv_vis )) && zle -M ''; _lv_vis=0; return; fi
  local out= m i t; local -i w=$(( COLUMNS - 16 ))
  (( w < 20 )) && w=20
  for (( i=1; i <= $#_lv_items; i++ )); do
    m=' '; (( i == _lv_idx )) && m='❯'
    t=${_lv_items[i]}; (( $#t > w )) && t="${t[1,w-1]}…"
    out+="$m ${(r:w:)t} [Histórico]"
    (( i < $#_lv_items )) && out+=$'\n'
  done
  zle -M "$out"; _lv_vis=1
}
_lv_redraw() {
  [[ $CONTEXT == start ]] && (( ! PENDING )) || return 0
  if [[ $LASTWIDGET == *(menu|complet|expand)* ]]; then   # não apaga o menu do Tab
    _lv_items=() _lv_last=$BUFFER _lv_orig=$BUFFER _lv_idx=0 _lv_vis=0; return 0
  fi
  if [[ $BUFFER != $_lv_last ]]; then
    _lv_last=$BUFFER
    if [[ $BUFFER == $_lv_set && $_lv_idx -gt 0 ]]; then :
    else _lv_idx=0; _lv_set=; _lv_orig=$BUFFER; _lv_search "$BUFFER"; fi
    _lv_show
  elif (( $#_lv_items )); then _lv_show
  fi
}
_lv_pick() {
  if (( _lv_idx )); then BUFFER=$_lv_items[_lv_idx]; else BUFFER=$_lv_orig; fi
  _lv_set=$BUFFER; CURSOR=$#BUFFER; POSTDISPLAY=
}
lv-down() {
  if (( $#_lv_items && _lv_idx < $#_lv_items )) && [[ -n $BUFFER ]]; then (( ++_lv_idx )); _lv_pick
  elif (( _lv_idx )); then :
  else zle down-line-or-history; fi
}
lv-up() {
  if (( _lv_idx )); then (( --_lv_idx )); _lv_pick
  else zle up-line-or-history; _lv_items=(); _lv_last=$BUFFER; _lv_orig=$BUFFER; _lv_show; fi
}
_lv_init() { _lv_items=() _lv_last= _lv_orig= _lv_set= _lv_idx=0 _lv_vis=0; }
zle -N lv-down; zle -N lv-up
autoload -Uz add-zle-hook-widget
add-zle-hook-widget line-pre-redraw _lv_redraw
add-zle-hook-widget line-init _lv_init
bindkey '^[[B' lv-down; bindkey '^[OB' lv-down
bindkey '^[[A' lv-up;   bindkey '^[OA' lv-up
