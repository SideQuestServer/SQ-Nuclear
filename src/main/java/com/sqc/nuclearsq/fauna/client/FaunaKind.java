package com.sqc.nuclearsq.fauna.client;

enum FaunaKind {
    SPIDER("spider", Rig.SPIDER, 1, 0.8f, 2.6f, 4, 4, 4),
    CAVE_SPIDER("cave_spider", Rig.SPIDER, 0.7f, 0.8f, 2.6f, 4, 4, 4),
    ZOMBIE("zombie", Rig.HUMAN, 1, 0.5f, 2.6f, 3, 5, 5),
    HUSK("husk", Rig.HUMAN, 1.0625f, 0.5f, 2.6f, 3, 5, 5),
    DROWNED("drowned", Rig.HUMAN, 1, 0.5f, 2.6f, 3, 5, 5),
    ZOMBIE_VILLAGER("zombie_villager", Rig.HUMAN, 1, 0.5f, 2.6f, 3, 5, 5),
    SKELETON("skeleton", Rig.BONES, 1, 0.5f, 3f, 3, 5, 5),
    STRAY("stray", Rig.BONES, 1, 0.5f, 3f, 3, 5, 5),
    BOGGED("bogged", Rig.BONES, 1, 0.5f, 3f, 3, 5, 5),
    WITHER_SKELETON("wither_skeleton", Rig.BONES, 1.2f, 0.5f, 3f, 3, 5, 5),
    CREEPER("creeper", Rig.CREEPER, 1, 0.5f, 2.2f, 4, 4, 3),
    COW("cow", Rig.BEAST, 1, 0.7f, 3.2f, 4, 4, 4),
    PIG("pig", Rig.BEAST, 1, 0.7f, 3.4f, 4, 4, 4),
    SHEEP("sheep", Rig.BEAST, 1, 0.7f, 2.9f, 4, 4, 4),
    CHICKEN("chicken", Rig.CHICKEN, 1, 0.3f, 3.6f, 4, 4, 4),
    WOLF("wolf", Rig.WOLF, 1, 0.5f, 4.4f, 4, 4, 4),
    WITHER("wither", Rig.WITHER, 1, 1, 4, 4, 4, 4),
    ENDER_DRAGON("ender_dragon", Rig.DRAGON, 1, 0.5f, 99, 4, 4, 4),
    WITCH("witch", Rig.FREE, 0.9375f, 0.5f, 0, false, "", ""),
    SLIME("slime", Rig.FREE, 0.5f, 0.25f, 0, false, "1:0.7", ""),
    PHANTOM("phantom", Rig.FREE, 1, 0.75f, 4, true, "0:1.05 1:0.63 2:0.7", ""),
    SILVERFISH("silverfish", Rig.FREE, 1, 0.3f, 0, false, "0:0.6 1:0.8", ""),
    GUARDIAN("guardian", Rig.FREE, 1, 0.5f, 13, true, "2:0.9", ""),
    ELDER_GUARDIAN("elder_guardian", Rig.FREE, 2.35f, 1.2f, 13, true, "2:0.9", ""),
    WARDEN("warden", Rig.FREE, 1, 0.9f, 0, false, "0:0.85 2:1", ""),
    BREEZE("breeze", Rig.FREE, 1, 0.5f, 0, false, "", ""),
    PILLAGER("pillager", Rig.FREE, 0.9375f, 0.5f, 0, false, "2:0.58", ""),
    VINDICATOR("vindicator", Rig.FREE, 0.9375f, 0.5f, 0, false, "0:0.57 1:1.07 2:1.05 3:0.57", ""),
    EVOKER("evoker", Rig.FREE, 0.9375f, 0.5f, 0, false, "", ""),
    ILLUSIONER("illusioner", Rig.FREE, 0.9375f, 0.5f, 0, false, "", ""),
    VEX("vex", Rig.FREE, 0.62f, 0.3f, -2, true, "0:0.75 1:1.53 2:1.45", ""),
    RAVAGER("ravager", Rig.FREE, 1, 1.1f, 0, false, "0:0.75 3:1.92", ""),
    BLAZE("blaze", Rig.FREE, 1, 0.5f, 0, true, "1:0.7 2:0.8", ""),
    GHAST("ghast", Rig.FREE, 2, 1.5f, -4.5f, true, "", ""),
    MAGMA_CUBE("magma_cube", Rig.FREE, 0.5f, 0.25f, 0, false, "1:0.7", ""),
    PIGLIN("piglin", Rig.FREE, 1, 0.5f, 0, false, "0:0.5 1:1.8 2:0.43", ""),
    PIGLIN_BRUTE("piglin_brute", Rig.FREE, 1, 0.5f, 0, false, "0:0.87 1:1.07 2:2.02 3:0.85", ""),
    HOGLIN("hoglin", Rig.FREE, 1, 0.7f, 0, false, "0:0.68 1:0.55 2:1.92", ""),
    ZOGLIN("zoglin", Rig.FREE, 1, 0.7f, 0, false, "0:0.68 1:0.55 2:1.92", ""),
    ENDERMAN("enderman", Rig.FREE, 1, 0.5f, 0, false, "0:0.65 1:0.75 3:0.93", ""),
    ENDERMITE("endermite", Rig.FREE, 1, 0.3f, 0, false, "0:0.6 1:0.8", ""),
    SHULKER("shulker", Rig.FREE, 1, 0, 0, false, "", ""),
    HORSE("horse", Rig.FREE, 1, 0.75f, 0, false, "2:0.7", "0 3"),
    DONKEY("donkey", Rig.FREE, 0.87f, 0.75f, 0, false, "0:0.7", "1 2 3"),
    MULE("mule", Rig.FREE, 0.92f, 0.75f, 0, false, "1:0.7", "2 3"),
    SKELETON_HORSE("skeleton_horse", Rig.FREE, 1, 0.75f, 0, false, "1:0.7", "2"),
    ZOMBIE_HORSE("zombie_horse", Rig.FREE, 1, 0.75f, 0, false, "1:0.7", "3"),
    LLAMA("llama", Rig.FREE, 1, 0.7f, 0, false, "", "1 2 3"),
    TRADER_LLAMA("trader_llama", Rig.FREE, 1, 0.7f, 0, false, "", "1 2 3"),
    CAMEL("camel", Rig.FREE, 1, 0.7f, 0, false, "", "1 3"),
    GOAT("goat", Rig.FREE, 1, 0.7f, 0, false, "", "1 3"),
    MOOSHROOM("mooshroom", Rig.FREE, 1, 0.7f, 0, false, "", "0 2 3"),
    VILLAGER("villager", Rig.FREE, 0.9375f, 0.5f, 0, false, "", ""),
    WANDERING_TRADER("wandering_trader", Rig.FREE, 0.9375f, 0.5f, 0, false, "", "0 2 3"),
    IRON_GOLEM("iron_golem", Rig.FREE, 1, 0.7f, 0, false, "0:0.52 1:0.5 2:0.75 3:0.45", ""),
    SNOW_GOLEM("snow_golem", Rig.FREE, 1, 0.5f, 0, false, "", ""),
    RABBIT("rabbit", Rig.FREE, 1, 0.3f, 0, false, "", "0 1 2 3"),
    FOX("fox", Rig.FREE, 1, 0.4f, 0, false, "0:1.33", "2 3"),
    CAT("cat", Rig.FREE, 0.8f, 0.4f, 0, false, "3:1.32", "0"),
    OCELOT("ocelot", Rig.FREE, 1, 0.4f, 0, false, "0:1.32", "1 3"),
    PANDA("panda", Rig.FREE, 1, 0.9f, 0, false, "4:0.7", ""),
    POLAR_BEAR("polar_bear", Rig.FREE, 1, 0.9f, 0, false, "0:0.68", "2 3 4"),
    ARMADILLO("armadillo", Rig.FREE, 1, 0.4f, 0, false, "", "0 3"),
    SNIFFER("sniffer", Rig.FREE, 1, 1.1f, 0, false, "", "1"),
    STRIDER("strider", Rig.FREE, 1, 0.5f, 0, false, "", "2 3"),
    TURTLE("turtle", Rig.FREE, 1, 0.7f, 0, false, "", "1"),
    PARROT("parrot", Rig.FREE, 1, 0.3f, 0, true, "", "2 3"),
    BEE("bee", Rig.FREE, 1, 0.4f, 12.5f, true, "0:0.7", ""),
    BAT("bat", Rig.FREE, 1, 0.25f, 0, true, "", ""),
    ALLAY("allay", Rig.FREE, 1, 0.4f, 16, true, "", ""),
    FROG("frog", Rig.FREE, 1, 0.3f, 0, false, "", ""),
    TADPOLE("tadpole", Rig.FREE, 1, 0.14f, 16, true, "", "1"),
    SQUID("squid", Rig.FREE, 1, 0.7f, 0, true, "", ""),
    GLOW_SQUID("glow_squid", Rig.FREE, 1, 0.7f, 0, true, "", ""),
    DOLPHIN("dolphin", Rig.FREE, 1, 0.7f, 13, true, "1:1", "2 3"),
    COD("cod", Rig.FREE, 1, 0.3f, 15, true, "", "1"),
    SALMON("salmon", Rig.FREE, 1, 0.4f, 15, true, "", "2"),
    TROPICAL_FISH("tropical_fish", Rig.FREE, 1, 0.15f, 15, true, "", "1"),
    PUFFERFISH("pufferfish", Rig.FREE, 1, 0.2f, 15, true, "", ""),
    AXOLOTL("axolotl", Rig.FREE, 1, 0.5f, 0, true, "1:0.92", ""),
    ZOMBIFIED_PIGLIN("zombified_piglin", Rig.HUMAN, 1, 0.5f, 2.9f, 4, 4, 4);

    enum Rig { SPIDER, HUMAN, BONES, CREEPER, BEAST, CHICKEN, WOLF, WITHER, DRAGON, FREE }

    final String id;
    final Rig rig;
    final float scale, shadow, runFrom;
    final int rests, walks, runs;
    final float mid;
    final boolean afloat;
    final int[] hits, idles;
    final float[] hitTimes;

    FaunaKind(String id, Rig rig, float scale, float shadow, float runFrom, int rests, int walks, int runs) {
        this(id, rig, scale, shadow, runFrom, rests, walks, runs, 0, false, "", "");
    }

    FaunaKind(String id, Rig rig, float scale, float shadow, float mid, boolean afloat, String hits, String idles) {
        this(id, rig, scale, shadow, 0, 4, 4, 4, mid, afloat, hits, idles);
    }

    FaunaKind(String id, Rig rig, float scale, float shadow, float runFrom, int rests, int walks, int runs, float mid, boolean afloat, String hits, String idles) {
        this.id = id;
        this.rig = rig;
        this.scale = scale;
        this.shadow = shadow;
        this.runFrom = runFrom;
        this.rests = rests;
        this.walks = walks;
        this.runs = runs;
        this.mid = mid;
        this.afloat = afloat;
        String[] pairs = hits.isEmpty() ? new String[0] : hits.split(" "), plays = idles.isEmpty() ? new String[0] : idles.split(" ");
        this.hits = new int[pairs.length];
        hitTimes = new float[pairs.length];
        for (int i = 0; i < pairs.length; i++) {
            this.hits[i] = pairs[i].charAt(0) - '0';
            hitTimes[i] = Float.parseFloat(pairs[i].substring(2));
        }
        this.idles = new int[plays.length];
        for (int i = 0; i < plays.length; i++) this.idles[i] = Integer.parseInt(plays[i]);
    }

    boolean humanoid() {
        return rig == Rig.HUMAN || rig == Rig.BONES;
    }

    boolean piglin() {
        return this == PIGLIN || this == PIGLIN_BRUTE;
    }

    boolean grazes() {
        return rig == Rig.BEAST || rig == Rig.CHICKEN;
    }
}
