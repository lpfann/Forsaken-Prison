package com.lpfann.forsakenprison;

import Spiel.model.Skill;
import Spiel.model.SkillTuning;
import Spiel.model.Entities.Player;

/** Zustände und Texte des Fertigkeitsbaums (ohne Android-Abhängigkeiten). */
final class SkillTreeText {

    enum State {
        LEARNED, LEARNABLE,
        /** Freigeschaltet, aber kein Punkt übrig. */
        NO_POINT,
        LOCKED_LEVEL, LOCKED_PREREQUISITE
    }

    private SkillTreeText() {
    }

    static State state(Player p, Skill s) {
        if (p.hasSkill(s)) {
            return State.LEARNED;
        }
        if (p.getLvl() < s.heroLevel) {
            return State.LOCKED_LEVEL;
        }
        Skill before = s.prerequisite();
        if (before != null && !p.hasSkill(before)) {
            return State.LOCKED_PREREQUISITE;
        }
        return p.canLearn(s) ? State.LEARNABLE : State.NO_POINT;
    }

    /** Ein oder zwei Zeilen unter dem Knoten. */
    static String[] status(Player p, Skill s) {
        switch (state(p, s)) {
            case LEARNED:
                return new String[]{"✓ gelernt"};
            case LEARNABLE:
                return new String[]{"+ lernbar"};
            case NO_POINT:
                return new String[]{"kein Punkt"};
            case LOCKED_LEVEL:
                return new String[]{"ab Stufe " + s.heroLevel};
            default:
                return new String[]{"benötigt", s.prerequisite().title};
        }
    }

    static String kind(Skill s) {
        return (s.isActive() ? "Aktive Fertigkeit" : "Passiv") + " · " + s.branch.title;
    }

    /** Kosten aktiver Fertigkeiten; leer bei passiven. */
    static String cost(Player p, Skill s) {
        if (!s.isActive()) {
            return "";
        }
        return "Mana: " + p.getManaCost(s) + "\nAbklingzeit: "
                + SkillTuning.seconds(s.cooldownMs) + " s";
    }

    static String requirements(Player p, Skill s) {
        StringBuilder text = new StringBuilder();
        text.append(p.getLvl() >= s.heroLevel ? "✓ Stufe " : "✗ ab Stufe ").append(s.heroLevel);
        Skill before = s.prerequisite();
        if (before != null) {
            text.append('\n').append(p.hasSkill(before) ? "✓ " : "✗ benötigt ")
                    .append(before.title);
        }
        return text.toString();
    }

    static int spent(Player p, Skill.Branch branch) {
        int n = 0;
        for (Skill s : Skill.values()) {
            if (s.branch == branch && p.hasSkill(s)) {
                n++;
            }
        }
        return n;
    }

    static int size(Skill.Branch branch) {
        int n = 0;
        for (Skill s : Skill.values()) {
            n += s.branch == branch ? 1 : 0;
        }
        return n;
    }

    static String points(int points) {
        return points == 1 ? "1 Punkt frei" : points + " Punkte frei";
    }

    static String contentDescription(Player p, Skill s) {
        String[] status = status(p, s);
        String state = status.length == 2 ? status[0] + " " + status[1]
                : status[0].replace("✓ ", "").replace("+ ", "");
        return s.title + ", " + (s.isActive() ? "aktiv" : "passiv") + ", " + s.branch.title
                + ", " + state;
    }

    /** Ausgewählter Knoten beim Öffnen: der erste lernbare, sonst der erste. */
    static Skill initialSelection(Player p) {
        for (Skill s : Skill.values()) {
            if (state(p, s) == State.LEARNABLE) {
                return s;
            }
        }
        return Skill.values()[0];
    }
}
