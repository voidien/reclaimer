package com.voidreclaimer.replicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;

/**
 * The line that says what one placed block is, as against what a craft makes ("Eight plates"): the lang key it is read from. The Replicator's
 * detail box shows it first for a recipe whose first result is a block item and the language has the key (the owner's answer of 2026-11-23, row
 * {@code t1123a-what-it-is-choices}). Lang only: no recipe field carries it, and a resource pack may add the key for a block of its own. Pure, so
 * a unit test can name the key without a game.
 */
public final class WhatItIs {
    /** A sentence's opening clause, to its first comma, colon or semicolon. */
    private static final Pattern CLAUSE = Pattern.compile("(.+?[,:;])(?=\\s)", Pattern.DOTALL);
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?](?=\\s+[A-Z0-9\"(%]|\\s*$)");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}']+");
    /** Words a cut inside a sentence must not leave it starting with. */
    private static final Set<String> JOINS = Set.of("and", "but", "or", "so", "then", "yet", "nor");
    /** The fewest words a cut inside a sentence leaves of it, so no scrap ("Named after the core.") stands alone. */
    static final int FEWEST_WORDS_LEFT = 5;

    private WhatItIs() {}

    /** {@code replicator.<namespace>.what_it_is.<name>}, where the block item is {@code <namespace>:<name>}. */
    public static String key(ResourceLocation blockItemId) {
        return "replicator." + blockItemId.getNamespace() + ".what_it_is." + blockItemId.getPath();
    }

    /**
     * {@code description} without the opening it repeats of {@code what}, for the detail box, which shows the two one under the other (the
     * owner's "Build it" on n1219b-idea-detail-box-repeat): each opening sentence, then each opening clause (to a comma, colon or semicolon),
     * whose words {@code what} holds in a row is left out, case and punctuation aside, and what is left starts with a capital. A clause stays
     * when leaving it out would start its sentence with a join ("but", "and") or leave fewer than {@link #FEWEST_WORDS_LEFT} words of it.
     * Only words the line above says go, so nothing new is lost; "" when the description says nothing more.
     */
    public static String unrepeated(String what, String description) {
        String said = " " + String.join(" ", words(what)) + " ";
        String rest = description.strip();
        while (!rest.isEmpty()) {
            Matcher end = SENTENCE_END.matcher(rest);
            String sentence = end.find() ? rest.substring(0, end.end()) : rest;
            if (repeats(said, sentence)) {
                rest = rest.substring(sentence.length()).stripLeading();
                continue;
            }
            Matcher clause = CLAUSE.matcher(sentence);
            if (!clause.lookingAt() || !repeats(said, clause.group(1))) {
                break;
            }
            List<String> left = words(sentence.substring(clause.end()));
            if (left.size() < FEWEST_WORDS_LEFT || JOINS.contains(left.get(0))) {
                break;
            }
            rest = rest.substring(clause.end()).stripLeading();
        }
        return rest.isEmpty() ? rest : rest.substring(0, 1).toUpperCase(Locale.ROOT) + rest.substring(1);
    }

    /** Whether {@code said} (its words, each with a space either side) holds every word of {@code piece}, in a row. */
    private static boolean repeats(String said, String piece) {
        List<String> words = words(piece);
        return !words.isEmpty() && said.contains(" " + String.join(" ", words) + " ");
    }

    /** The words of {@code text}, lower case, hyphens and other marks between them dropped ("sneak-use" is "sneak", "use"). */
    private static List<String> words(String text) {
        List<String> out = new ArrayList<>();
        Matcher word = WORD.matcher(text.toLowerCase(Locale.ROOT));
        while (word.find()) {
            out.add(word.group());
        }
        return out;
    }
}
