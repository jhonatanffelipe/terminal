# Integração com o tablet.
# As abas abrem em /sdcard, o armazenamento que o app Arquivos mostra.
# cd sem argumento volta para lá; cd ~ vai para a pasta particular do Ubuntu.
cd() {
  if (( $# == 0 )) && [[ -n $TERMINAL_INICIO && -d $TERMINAL_INICIO ]]; then
    builtin cd "$TERMINAL_INICIO"
  else
    builtin cd "$@"
  fi
}
# Refaz o cache do autocomplete em segundo plano quando ele muda.
if [[ -s ~/.zcompdump && ( ! -e ~/.zcompdump.zwc || ~/.zcompdump -nt ~/.zcompdump.zwc ) ]]; then
  { zcompile ~/.zcompdump } &>/dev/null &!
fi
