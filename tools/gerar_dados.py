#!/usr/bin/env python3
"""Gera sons.json, traducoes, tags e tipo de dano."""
import json, os
R = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")

def w(path, data):
    p = os.path.join(R, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")

SONS = ["awaken", "eyes", "shockwave", "crush", "judgment", "rupture", "grasp", "rage",
        "final_charge", "final_blast", "attack", "annoyed", "victory", "taunt"]
w("assets/nahidwin/sounds.json", {s: {"subtitle": f"subtitles.nahidwin.{s}", "sounds": [f"nahidwin:{s}"]} for s in SONS})

# chave: (pt_br, en_us)
T = {
    "entity.nahidwin.totem": ("Totem Desperto", "Awakened Totem"),
    "entity.nahidwin.vfx": ("Manifestação", "Manifestation"),
    "title.nahidwin.awaken": ("NAH, I'D WIN.", "NAH, I'D WIN."),
    "title.nahidwin.verdict": ("VEREDITO FINAL", "FINAL VERDICT"),
    "death.attack.nahidwin.verdict": ("%1$s perdeu para o totem de %2$s", "%1$s lost to %2$s's totem"),
    "death.attack.nahidwin.verdict.player": ("%1$s perdeu para o totem de %2$s", "%1$s lost to %2$s's totem"),
    "ability.nahidwin.soul_crusher": ("ESMAGADOR DE ALMAS", "SOUL CRUSHER"),
    "ability.nahidwin.divine_judgment": ("JULGAMENTO DIVINO", "DIVINE JUDGMENT"),
    "ability.nahidwin.rupture": ("RUPTURA", "RUPTURE"),
    "ability.nahidwin.eternal_grasp": ("GARRAS ETERNAS", "ETERNAL GRASP"),
    "ability.nahidwin.wrath_of_the_fallen": ("IRA DOS CAÍDOS", "WRATH OF THE FALLEN"),
    "ability.nahidwin.final_verdict": ("VEREDITO FINAL", "FINAL VERDICT"),
    "chat.nahidwin.vengeance.0": ("Você achou que podia matar ele? Nah, I'd win.", "You thought you could kill him? Nah, I'd win."),
    "chat.nahidwin.vengeance.1": ("Eu só ia salvar você. Agora é pessoal.", "I was only going to save you. Now it's personal."),
    "chat.nahidwin.vengeance.2": ("Quem foi? Não, deixa. Vai ser todo mundo.", "Who did it? Never mind. It'll be everyone."),
    "chat.nahidwin.victory.0": ("Fácil demais.", "Too easy."),
    "chat.nahidwin.victory.1": ("Eu avisei. Na verdade não avisei.", "I warned them. Actually, I didn't."),
    "chat.nahidwin.victory.2": ("Próximo?", "Next?"),
    "chat.nahidwin.victory.3": ("Você viu aquilo? Claro que viu, fui eu.", "Did you see that? Of course, it was me."),
    "chat.nahidwin.taunt.0": ("*encara o horizonte com desprezo*", "*stares at the horizon with contempt*"),
    "chat.nahidwin.taunt.1": ("Alguém aí quer tentar a sorte?", "Anyone feeling lucky?"),
    "chat.nahidwin.taunt.2": ("Você fica na frente. Brincadeira. Fica atrás.", "You go first. Kidding. Stay back."),
    "chat.nahidwin.taunt.3": ("Imortalidade é o mínimo. Eu faço hora extra.", "Immortality is the bare minimum. I do overtime."),
    "chat.nahidwin.creeper.0": ("Explodir? Na MINHA presença?", "Exploding? In MY presence?"),
    "chat.nahidwin.goodbye.0": ("Vou descansar. Tente não morrer.", "Going to rest. Try not to die."),
    "chat.nahidwin.goodbye.1": ("Se precisar, é só quase morrer.", "If you need me, just almost die."),
    "command.nahidwin.awaken": ("O totem despertou.", "The totem has awakened."),
    "command.nahidwin.rage": ("O totem está FURIOSO.", "The totem is FURIOUS."),
    "command.nahidwin.calm": ("O totem se acalmou (por 30 s).", "The totem calmed down (for 30 s)."),
    "command.nahidwin.attack": ("Ataque executado.", "Attack executed."),
    "command.nahidwin.final": ("Veredito Final iniciado.", "Final Verdict started."),
    "command.nahidwin.reset": ("Estado do totem reiniciado.", "Totem state reset."),
    "command.nahidwin.busy": ("O totem está ocupado julgando. Espere.", "The totem is busy judging. Wait."),
    "command.nahidwin.unavailable": ("Indisponível agora.", "Unavailable right now."),
    "command.nahidwin.info.sleeping": ("Totem: adormecido.", "Totem: sleeping."),
    "command.nahidwin.info.awake": ("Totem: %s | raiva %s | ameaças %s | resta %ss | recargas: %s",
                                    "Totem: %s | anger %s | threats %s | %ss left | cooldowns: %s"),
}
SUB = {"awaken": ("Totem desperta", "Totem awakens"), "eyes": ("Olhos se acendem", "Eyes ignite"),
       "shockwave": ("Onda de choque", "Shockwave"), "crush": ("Almas esmagadas", "Souls crushed"),
       "judgment": ("Julgamento", "Judgment"), "rupture": ("Chão se rompe", "Ground ruptures"),
       "grasp": ("Mãos agarram", "Hands grasp"), "rage": ("Totem ruge", "Totem roars"),
       "final_charge": ("Céu se carrega", "Sky charges"), "final_blast": ("Veredito", "Verdict"),
       "attack": ("Totem ataca", "Totem strikes"), "annoyed": ("Totem resmunga", "Totem grumbles"),
       "victory": ("Totem comemora", "Totem celebrates"), "taunt": ("Totem provoca", "Totem taunts")}
for k, v in SUB.items():
    T[f"subtitles.nahidwin.{k}"] = v
# cutscene de execucao
T.update({
    "ability.nahidwin.execution": ("EXECUÇÃO", "EXECUTION"),
    "title.nahidwin.erase": ("APAGADO.", "ERASED."),
    "command.nahidwin.no_target": ("Nenhum alvo: mire num mob (não boss) ou chame um por perto.", "No target: aim at a mob (not a boss) or get one nearby."),
    "chat.nahidwin.cutscene_play.0": ("Peraí... CADÊ o totem? Achou!", "Where did the totem go? Peekaboo!"),
    "chat.nahidwin.cutscene_play.1": ("Olha essa voltinha. Dez de dez.", "Check out this spin. Ten out of ten."),
    "chat.nahidwin.cutscene_play.2": ("Calma, deixa eu me exibir um pouco.", "Hold on, let me show off a little."),
    "chat.nahidwin.cutscene_nod.0": ("Aquele ali? Deixa comigo.", "That one? Leave it to me."),
    "chat.nahidwin.cutscene_nod.1": ("*acena com a cabeça* Fica olhando.", "*nods* Watch this."),
    "chat.nahidwin.cutscene_nod.2": ("Você merece um show. Ele não.", "You deserve a show. It doesn't."),
    "chat.nahidwin.cutscene_after.0": ("Viu? Sem bagunça. Quase.", "See? No mess. Mostly."),
    "chat.nahidwin.cutscene_after.1": ("Tava com uma fome...", "I was starving..."),
    "chat.nahidwin.cutscene_after.2": ("Nota? Pode dar onze.", "Rate it. Eleven is fine."),
})

w("assets/nahidwin/lang/pt_br.json", {k: v[0] for k, v in T.items()})
w("assets/nahidwin/lang/en_us.json", {k: v[1] for k, v in T.items()})

w("data/nahidwin/damage_type/verdict.json", {"message_id": "nahidwin.verdict", "exhaustion": 0.0, "scaling": "never"})
w("data/nahidwin/tags/block/breakable.json", {"replace": False, "values": [
    "#minecraft:leaves", "#minecraft:flowers", "minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern",
    "minecraft:large_fern", "minecraft:dead_bush", "minecraft:snow", "minecraft:cobweb", "minecraft:vine",
    "minecraft:brown_mushroom", "minecraft:red_mushroom"]})
w("pack.mcmeta", {"pack": {"description": "Nah I'd Win Totem", "pack_format": 34}})
