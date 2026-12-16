# NAH I'D WIN TOTEM
Mod para Minecraft Java 1.21.1 + Forge 52.1.2 + Java 21. *"You thought you could kill me?"*

> **Estado:** código-fonte completo, **ainda não compilado nem testado no jogo**. Não há JAR neste pacote.

## Gerar o JAR
**No seu computador** (precisa de JDK 21 e internet):

    Windows:      gradlew.bat build
    Linux/macOS:  ./gradlew build

O JAR sai em `build/libs/`. A primeira compilação baixa o Gradle, o Forge e os arquivos do Minecraft e pode demorar; o workflow do GitHub usa Java 21 e repete automaticamente a compilação em caso de falha temporária de rede.

**Sem instalar nada:** envie a pasta para um repositório no GitHub (incluindo `.github/`),
abra a aba *Actions*, espere "Compilar mod" e baixe o artefato `nahidwin-jar`.

Para testar em desenvolvimento: `gradlew runClient` (ou `runServer`).

## Instalar
1. Instale o Forge 52.1.2 para Minecraft 1.21.1.
2. Copie o JAR para a pasta `mods/`. Em multiplayer, servidor **e** clientes precisam do mod.

## Como funciona
Quando um Totem da Imortalidade comum salva você, o totem desperta: a tela escurece, a câmera se volta
para ele, os inimigos congelam, os olhos acendem e uma onda de energia se espalha. Ele fica ao seu lado
por 90 s (configurável) atacando sozinho e usando habilidades.

| Habilidade | Efeito | Quando ele escolhe |
|---|---|---|
| Soul Crusher | suspende e arremessa os inimigos | 4 ou mais ameaças |
| Divine Judgment | símbolo e coluna de energia no alvo principal | boss ou alvo único |
| Rupture | onda pelo terreno, blocos flutuantes | 2 ou mais ameaças |
| Eternal Grasp | mãos espectrais prendem e ferem | 3 ou mais, ou você quase morto |
| Wrath of the Fallen | fúria: mais rápido, ataques e recargas acelerados | raiva alta |

**Humores:** CALM, CURIOUS, ANNOYED, ANGRY, FURIOUS, PROTECTIVE. Dano em você aumenta a raiva;
com vida baixa ele se coloca entre você e a ameaça. Cada humor muda cor, partículas, movimento e ritmo.

**Inimigos:** zumbis (golpe sagrado), esqueletos (enfraquece e destrói flechas), creepers (desarma e
arremessa), aranhas (prende), pillagers (marca), endermen (impede teleporte), Wither Skeletons (remove
Wither), mobs hostis de outros mods (classe `Enemy`) e bosses (dano limitado, imunes a controle).
Neutros só viram alvo se atacarem você.

## Cutscene de execução
O totem paralisa o alvo (o mob na sua mira ou a ameaça mais próxima), encara você, brinca, olha o alvo,
acena com a cabeça e **se transforma num golem dourado gigante** (corpo de ouro com pedra e vinhas, olhos
verdes e uma boca de verdade, que abre e rosna). Então sorteia um final, todo ele feito pelas mãos do golem:

- **Esmagar (`esmagar`):** o punho sobe e desce com a palma aberta, prensando o mob contra o chão. Ele é achatado, o sangue espirra e vira poça.
- **Palmas (`palmas`):** as duas mãos vêm dos lados e batem uma na outra com o mob no meio.
- **Fatiar (`fatiar`):** quatro golpes de mão cortam o mob em até 16 pedaços, que se abrem mostrando carne, gordura e osso por dentro.
- **Arremessar (`arremessar`):** agarra, quebra os ossos e joga o mob para o espaço. Cena do mob flutuando, olhando a Terra; o golem surge atrás dele e o devolve como um meteoro. Cratera e explosão.
- **Cabeça (`cabeca`):** levanta o mob pela cabeça e aperta até estourar. O corpo fica sangrando pelo pescoço e cai.
- **Railgun (`railgun`):** o golem pega você na palma da mão e o leva para longe, sobe aos céus e dispara um raio orbital que evapora o círculo de uma chunk **até a bedrock**.

Depois o golem encolhe, volta até você, brinca e vai embora. Bosses e jogadores nunca são alvo.
Comandos: `/nahidwin cutscene` (sorteia), `esmagar`, `palmas`, `fatiar`, `arremessar`, `cabeca`, `railgun`.

**Atenção:** a cratera (esmagar, arremessar) e o railgun são **permanentes**. O railgun sozinho nunca entra no
sorteio automático (`automaticRailgun = false`); pelo comando sempre funciona. Se outro jogador estiver dentro do
círculo, o terreno é poupado (só o visual acontece). `railgunRadius = 0` ou `railgunDestroysTerrain = false` deixam o
raio só visual, `craterRadius = 0` desliga as crateras e `disabledFinishers` desliga finais específicos.
O sangue é só visual (partículas, poças e respingos na tela).

## Comandos
`/nahidwin awaken | rage | calm | attack | cutscene | esmagar | palmas | fatiar | arremessar | cabeca | railgun | reset | info`

Exigem cheats/OP nível 2 (exceto `info`); ajuste em `commandPermissionLevel`. Nenhum exige morrer.

## Configuração
`config/nahidwin-common.toml` (regras) e `config/nahidwin-client.toml` (câmera, tela, volume) são
criados na primeira execução. Há exemplos em `config-exemplo/`.

**Blocos:** Rupture só quebra o que está na tag `data/nahidwin/tags/block/breakable.json` (folhas, flores,
grama alta, neve, teias...). Respeita `mobGriefing`, proteção de spawn, modo aventura e mods de claim
que cancelam `BlockEvent.BreakEvent`. Amplie a tag por datapack se quiser mais destruição.

## Roteiro de teste
1. O jogo abre e o log mostra `O totem esta dormindo`, sem erros de `nahidwin`.
2. `/summon zombie` algumas vezes e `/nahidwin awaken`: tela escura, câmera, olhos, onda, título.
3. `/nahidwin attack` várias vezes, depois `rage`, `info`, `calm`, `reset`.
4. Em Survival, segure um totem e tome dano fatal: o despertar deve acontecer sozinho.
5. `/summon wither` e confira que ele não morre num golpe.
6. Num mundo com cercas, baús e plantas, use Rupture: só plantas devem quebrar.
7. Em servidor dedicado, com dois jogadores: nenhum totem deve ferir o outro jogador ou seus pets.

## Organização
`ai/` decisões e ameaças · `combat/` habilidades e dano · `session/` ciclo de vida · `entity/` ·
`client/` animações e efeitos · `network/` · `config/` · `command/` · `tools/` geradores de texturas e sons (rode `gerar_assets.py` e depois `gerar_texturas_golem.py`, que sobrescreve o atlas do totem).
