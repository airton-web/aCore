# aCore

Plugin base modular para servidores **Paper/Spigot**, com sistema Essentials completo, banco de dados assíncrono (**SQLite** e **MySQL**), suporte a **Small Caps**, **degradês RGB (MiniMessage + Hex)**, **Nametags**, **Mensagens Automáticas** e integração com **PlaceholderAPI**.

---

## Funcionalidades

- **Essentials & Staff/Utilidades:** Spawn, Homes, Warps, TPA (cooldown + expiração), Heal, Feed, Fly, Gamemode (`/gamemode`, `/gm0`–`/gm3`), Nick persistente, Ping, Clear Chat, `/vanish`, `/tp`, `/tphere`, `/invsee`, `/enderchest`, `/aviso`, `/trash`, `/craft` e `/repair [all]`.
- **Chat Local e Global (`/g`):** chat local com raio configurável (`chat.local-radius`) e chat global `/g <mensagem>`, integrados às tags do servidor e cores por permissão (`acore.chat.color`).
- **Tags (Staff, Influencer, VIPs e Membro) + Suporte ao plugin TAB:**
  - 14 tags configuradas em ordem de prioridade: `Master`, `Gerente`, `Administrador`, `Moderador`, `Suporte`, `Aprendiz`, `Influencer`, `Investidor`, `Magma`, `MVP+`, `MVP`, `VIP+`, `VIP` e `Membro`.
  - Detecta automaticamente o plugin **TAB** para evitar conflito de scoreboard e expõe `%acore_tag%`, `%acore_tag_suffix%`, `%acore_tag_name%` e `%acore_tag_weight%` via PlaceholderAPI.
- **Sistema de Kits (`/kit`):** menu GUI interativo e comando `/kit <nome>` com cooldown salvo no banco (`kit_cooldowns`), configuráveis em `kits:` no `config.yml`.
- **Boas-vindas, MOTD e Proteções de Spawn:** título + som ao entrar, mensagens customizadas de entrada/saída, MOTD em 2 linhas e proteção de spawn (PvP, dano, fome e chuva) por mundo.
- **Visual moderno (Small Caps + Degradês):**
  - Suporte simultâneo a tags MiniMessage (`<gradient:#00FF87:#60EFFF>texto</gradient>`), hex legado (`&#RRGGBB`) e códigos `&`.
  - Conversão automática para **Small Caps** configurável em `config.yml`, preservando tags de cor, placeholders `%...%` e `/comandos`.
- **Nametags nativas (Scoreboard/Team):**
  - Grupos configuráveis por permissão e prioridade de ordenação no Tab.
  - Suporte a degradês, Small Caps e placeholders do **PlaceholderAPI** (incluindo placeholders individuais por jogador).
- **Mensagens Automáticas (Auto-Messages):**
  - Broadcast periódico configurável (sequencial ou aleatório), com suporte a múltiplas linhas (`\n`), `%prefix%`, degradês e Small Caps.
- **Banco de dados otimizado (SQLite / MySQL):**
  - Conexão persistente com modo `WAL` no SQLite e fila assíncrona single-thread (`aCore-DB`) para evitar travamentos na main thread.
  - Cache em memória para Homes e Warps, com limpeza automática ao sair do servidor.
- **API pública (`ACoreAPI`)** e **PlaceholderAPI**.

---

## Requisitos

- **Java:** 17+
- **Servidor:** Paper 1.20.4+ (compatível com 1.21.x)
- **Opcional:** [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) (`softdepend`)

---

## Comandos e Permissões

| Comando | Uso | Permissão | Descrição |
| :--- | :--- | :--- | :--- |
| `/acore` | `/acore reload` | `acore.admin` | Recarrega `config.yml`, `messages.yml`, warps, nametags e mensagens automáticas. |
| `/spawn` | `/spawn` | `essentials.spawn` | Teleporta para o spawn do mundo. |
| `/setspawn` | `/setspawn` | `essentials.setspawn` | Define o spawn do mundo na sua posição. |
| `/home` | `/home [nome]` | `essentials.home` | Teleporta para uma casa (padrão: `home`). |
| `/sethome` | `/sethome [nome]` | `essentials.sethome` | Define uma casa (padrão: `home`). |
| `/delhome` | `/delhome <nome>` | `essentials.delhome` | Remove uma casa. |
| `/tpa` | `/tpa <jogador>` | `essentials.tpa` | Envia pedido de teleporte (cooldown 5s, expira em 60s). |
| `/tpaccept` | `/tpaccept` | `essentials.tpaccept` | Aceita o pedido de TPA pendente. |
| `/tpdeny` | `/tpdeny` | `essentials.tpdeny` | Recusa o pedido de TPA pendente. |
| `/heal` | `/heal [jogador]` | `essentials.heal` | Restaura vida, fome e apaga fogo. |
| `/feed` | `/feed [jogador]` | `essentials.feed` | Restaura barra de fome e saturação. |
| `/fly` | `/fly [jogador]` | `essentials.fly` | Ativa ou desativa o modo voo. |
| `/gamemode` | `/gamemode <modo> [jogador]` | `essentials.gamemode` | Altera o modo de jogo (`survival`, `creative`, `adventure`, `spectator`). |
| `/gm0`–`/gm3` | `/gm0` `/gm1` `/gm2` `/gm3 [jogador]` | `essentials.gamemode` | Atalhos rápidos para Survival, Creative, Adventure e Spectator. |
| `/chat` | `/chat` | `essentials.chat` | Limpa o chat global do servidor. |
| `/nick` | `/nick <apelido>` | `essentials.nick` | Altera seu apelido (salvo no banco de dados). |
| `/ping` | `/ping` | `essentials.ping` | Exibe seu ping atual em ms. |
| `/warp` | `/warp <nome>` | `essentials.warp` | Teleporta para um warp. |
| `/setwarp` | `/setwarp <nome>` | `essentials.setwarp` | Cria ou atualiza um warp. |
| `/delwarp` | `/delwarp <nome>` | `essentials.delwarp` | Remove um warp. |
| `/g` | `/g <mensagem>` | `essentials.chat.global` | Envia mensagem no chat global (alias `/global`). |
| `/kit` | `/kit [nome]` | `essentials.kit` | Abre o menu GUI de kits ou resgata um kit diretamente. |
| `/vanish` | `/vanish` | `essentials.vanish` | Fica invisível para jogadores sem `essentials.vanish.see` (alias `/v`). |
| `/tp` | `/tp <jogador> [destino]` | `essentials.tp` | Teleporta até um jogador ou um jogador até outro. |
| `/tphere` | `/tphere <jogador>` | `essentials.tphere` | Puxa um jogador até você (alias `/s`). |
| `/invsee` | `/invsee <jogador>` | `essentials.invsee` | Abre o inventário de outro jogador. |
| `/enderchest` | `/enderchest [jogador]` | `essentials.enderchest` | Abre seu Ender Chest (ou de outro com `essentials.enderchest.others`). |
| `/aviso` | `/aviso <mensagem>` | `essentials.broadcast` | Envia anúncio global com som (aliases `/broadcast`, `/bc`). |
| `/trash` | `/trash` | `essentials.trash` | Abre uma lixeira portátil (alias `/lixeira`). |
| `/craft` | `/craft` | `essentials.craft` | Abre uma bancada de trabalho portátil (alias `/wb`). |
| `/repair` | `/repair [all]` | `essentials.repair` | Conserta o item na mão ou todo o inventário (`essentials.repair.all`). |

> A permissão `essentials.*` (padrão `op`) concede acesso a todos os comandos de Essentials.

---

## Placeholders (PlaceholderAPI)

| Placeholder | Retorno |
| :--- | :--- |
| `%acore_prefix%` | Prefixo formatado do plugin. |
| `%acore_tag%` | Tag formatada do jogador (pronta para `tabprefix`/`tagprefix` no plugin TAB). |
| `%acore_tag_suffix%` | Sufixo da tag do jogador. |
| `%acore_tag_name%` | ID do grupo da tag (`master`, `magma`, `vip`, `membro`, etc.). |
| `%acore_tag_weight%` | Peso numérico de ordenação da tag (`00`–`13`). |
| `%acore_nick%` | Display name / apelido atual do jogador. |
| `%acore_homes_count%` | Quantidade de casas do jogador. |
| `%acore_homes%` | Lista com os nomes das casas separadas por vírgula. |
| `%acore_warps_count%` | Total de warps cadastrados no servidor. |
| `%acore_ping%` | Ping atual do jogador em ms. |

---

## Configuração (`config.yml`)

- **`small-caps.enabled`:** ativa ou desativa a fonte Small Caps globalmente.
- **`database`:** escolha entre `sqlite` (padrão, sem configuração externa) ou `mysql`.
- **`nametags`:** configure grupos em ordem de prioridade (`owner`, `admin`, `vip`, `default`) com `permission`, `prefix` e `suffix`.
- **`auto-messages`:** defina `enabled`, `interval-seconds`, `random` e a lista de `messages`.

---

## Como compilar

```bash
mvn clean package
```

O JAR gerado ficará em `target/aCore-1.1.0.jar`.

---

## Estrutura do Projeto

```text
src/main/java/com/acore/
├── ACore.java                  # Classe principal do plugin
├── api/ACoreAPI.java           # API estática para outros plugins
├── command/                    # BaseCommand e CommandManager
├── essentials/                 # EssentialsCommand (todos os comandos)
├── listener/PlayerListener.java# Eventos de join/quit, nick e nametag
├── manager/                    # Config, Database, Home, Warp, Tpa, Nametag, AutoMessage
├── placeholders/               # Expansão do PlaceholderAPI
└── utils/TextUtil.java         # Small Caps + MiniMessage + Hex/Legado
```
