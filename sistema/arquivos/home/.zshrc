ZSH_THEME_TERM_TITLE_IDLE="%~"          # título das abas
# ── Spaceship ────────────────────────────────────────────────
SPACESHIP_PROMPT_ORDER=(
  user          # Username section
  dir           # Current directory section
  host          # Hostname section
  git           # Git section (git_branch + git_status)
  hg            # Mercurial section (hg_branch  + hg_status)
  exec_time     # Execution time
  line_sep      # Line break
  jobs          # Background jobs indicator
  exit_code     # Exit code section
  char          # Prompt character
)
SPACESHIP_USER_SHOW=always
SPACESHIP_PROMPT_ADD_NEWLINE=false
SPACESHIP_PROMPT_ASYNC=false
SPACESHIP_CHAR_SYMBOL="❯"
SPACESHIP_CHAR_SUFFIX=" "

# ── Oh My Zsh ────────────────────────────────────────────────
export ZSH="$HOME/.oh-my-zsh"
_tema=$(<~/.config/terminal/tema)
ZSH_THEME=""
[[ $_tema == spaceship ]] && ZSH_THEME="spaceship"
zstyle ':omz:update' mode disabled      # atualize com: omz update
ZSH_DISABLE_COMPFIX=true
ZSH_COMPDUMP=$HOME/.zcompdump           # cache fixo: abre bem mais rápido
ZSH_CACHE_DIR=$HOME/.zsh_cache
DISABLE_MAGIC_FUNCTIONS=true
plugins=(git)
zmodload zsh/complist               # antes do compinit, para o menu do Tab
source $ZSH/oh-my-zsh.sh

# ── Zinit ────────────────────────────────────────────────────
source "$HOME/.local/share/zinit/zinit.git/zinit.zsh"
autoload -Uz _zinit
(( ${+_comps} )) && _comps[zinit]=_zinit
zinit wait lucid light-mode for \
    zdharma-continuum/zinit-annex-as-monitor \
    zdharma-continuum/zinit-annex-bin-gem-node \
    zdharma-continuum/zinit-annex-patch-dl \
    zdharma-continuum/zinit-annex-rust
### End of Zinit's installer chunk

# ── Autocomplete ─────────────────────────────────────────────
source ~/.config/terminal/listview.zsh
zinit light zdharma-continuum/fast-syntax-highlighting
zinit light zsh-users/zsh-autosuggestions
zinit light zsh-users/zsh-completions
ZSH_AUTOSUGGEST_HIGHLIGHT_STYLE='fg=8'
ZSH_AUTOSUGGEST_STRATEGY=(history completion)
ZSH_AUTOSUGGEST_BUFFER_MAX_SIZE=60
ZSH_AUTOSUGGEST_CLEAR_WIDGETS+=(lv-down lv-up menu-select)
zstyle ':completion:*' menu select
zstyle ':completion:*' matcher-list 'm:{a-zA-Z}={A-Za-z}' 'r:|=*' 'l:|=* r:|=*'
bindkey '^I' menu-select                # Tab = MenuComplete
bindkey -M menuselect '^[[Z' reverse-menu-complete

# ── Tema do prompt (troque com: tema joker | spaceship | ohmyposh) ─
if [[ $_tema == ohmyposh ]] && (( $+commands[oh-my-posh] )); then
  eval "$(oh-my-posh init zsh --config ~/joker_custom.omp.json)"
elif [[ $_tema != spaceship ]]; then
  source ~/.config/terminal/joker.zsh
fi

# ── Preferências ─────────────────────────────────────────────
unsetopt PROMPT_SP
HISTSIZE=20000 SAVEHIST=20000
setopt hist_ignore_all_dups share_history
export EDITOR=nano
export LS_COLORS="$LS_COLORS:ow=1;34:tw=1;34:"
export PATH="$HOME/.local/bin:$PATH"

# Terminal-Icons
alias ls='eza --icons=auto --group-directories-first'
alias ll='eza -l --icons=auto --group-directories-first --git'
alias la='eza -la --icons=auto --group-directories-first --git'
alias bat='batcat --theme=ansi'

# Atalhos
alias g=git
atlas() { cd /sdcard/www/atlas 2>/dev/null || cd ~/www/atlas; }
alias cda=atlas

source ~/.config/terminal/tablet.zsh
