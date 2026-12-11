package io.github.fishgames.vectrum.datagen;

import com.google.gson.JsonObject;
import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.registry.ModBlocks;
import io.github.fishgames.vectrum.registry.ModItems;
import net.minecraft.Util;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/** Writes {@code assets/vectrum/lang/<locale>.json} for "en_us" and "de_de". */
public final class ModLanguageProvider implements DataProvider {
    /** Tooltip sentence of the click fields. */
    private static final String CLICK_HINT_DE = "Linksklick addiert, Rechtsklick zieht ab: 1, mit Shift 10, mit Strg 100, mit Shift und Strg 1000.";
    private static final String CLICK_HINT_EN = "Left click adds, right click subtracts: 1, with shift 10, with ctrl 100, with shift and ctrl 1000.";

    private final PackOutput.PathProvider paths;
    private final String locale;

    public ModLanguageProvider(PackOutput output, String locale) {
        this.paths = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "lang");
        this.locale = locale;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        JsonObject json = new JsonObject();
        translations((key, value) -> json.addProperty(key, value));
        return DataProvider.saveStable(cache, json, paths.json(Vectrum.id(locale)));
    }

    private void translations(BiConsumer<String, String> out) {
        boolean german = locale.equals("de_de");

        out.accept("itemGroup." + Vectrum.MOD_ID + ".main", Vectrum.MOD_NAME);

        out.accept(Util.makeDescriptionId("block", ModBlocks.ITEM_PIPE.id()),
                "Item Pipe");
        out.accept(Util.makeDescriptionId("block", ModBlocks.FLUID_PIPE.id()),
                "Fluid Pipe");
        out.accept(Util.makeDescriptionId("block", ModBlocks.ENERGY_CABLE.id()),
                "Energy Cable");
        out.accept(Util.makeDescriptionId("block", ModBlocks.NETWORK_CABLE.id()),
                "Network Cable");
        out.accept(Util.makeDescriptionId("block", ModBlocks.CODER.id()), "Coder");
        out.accept("type." + Vectrum.MOD_ID + ".digital", german ? "Digital" : "Digital");
        out.accept("message." + Vectrum.MOD_ID + ".coder_networks",
                german ? "Netze: %s" : "Networks: %s");
        out.accept("message." + Vectrum.MOD_ID + ".network_digital",
                german ? "Digitales Netz #%s: %s Bausteine, %s Coder, Funknetze: %s"
                        : "Digital network #%s: %s blocks, %s coders, wireless networks: %s");
        out.accept(Util.makeDescriptionId("block", ModBlocks.WIRELESS_TRANSPORTER.id()),
                german ? "Wireless Transporter" : "Wireless Transporter");
        out.accept("command." + Vectrum.MOD_ID + ".network.none", german ? "Es gibt noch keine Funknetze." : "There are no wireless networks yet.");
        out.accept("command." + Vectrum.MOD_ID + ".network.entry",
                german ? "Netz %s \"%s\" (%s, %s), Besitzer %s, %s Bausteine" : "Network %s \"%s\" (%s, %s), owner %s, %s blocks");
        out.accept("command." + Vectrum.MOD_ID + ".network.created", german ? "Netz %s \"%s\" angelegt." : "Created network %s \"%s\".");
        out.accept("command." + Vectrum.MOD_ID + ".network.renamed", german ? "Netz %s hei\u00dft jetzt \"%s\"." : "Network %s is now called \"%s\".");
        out.accept("command." + Vectrum.MOD_ID + ".network.visibility", german ? "Netz %s ist jetzt %s." : "Network %s is now %s.");
        out.accept("command." + Vectrum.MOD_ID + ".network.deleted", german ? "Netz %s gel\u00f6scht." : "Deleted network %s.");
        out.accept("command." + Vectrum.MOD_ID + ".network.unknown", german ? "Es gibt kein Netz %s." : "There is no network %s.");
        out.accept("command." + Vectrum.MOD_ID + ".network.not_wireless",
                german ? "Bei %s steht kein Wireless Transporter und kein Coder." : "There is no wireless transporter or coder at %s.");
        out.accept("command." + Vectrum.MOD_ID + ".network.show",
                german ? "Bei %s: Netze %s" : "At %s: networks %s");
        out.accept("command." + Vectrum.MOD_ID + ".network.joined",
                german ? "Der Block bei %s ist jetzt in Netz %s." : "The block at %s joined network %s.");
        out.accept("command." + Vectrum.MOD_ID + ".network.left",
                german ? "Der Block bei %s hat Netz %s verlassen." : "The block at %s left network %s.");
        out.accept("message." + Vectrum.MOD_ID + ".wireless_info",
                german ? "Funk: %s Netze (%s)" : "Wireless: %s networks (%s)");
        out.accept("message." + Vectrum.MOD_ID + ".wireless_no_network",
                german ? "Funk: in keinem Netz. Netze w\u00e4hlst du \u00fcber den Knopf \"Netze\" im Screen."
                        : "Wireless: in no network. Choose networks with the \"Networks\" button in the screen.");
        out.accept(Util.makeDescriptionId("block", ModBlocks.REDSTONE_CABLE.id()),
                "Redstone Cable");
        out.accept("message." + Vectrum.MOD_ID + ".upgrade_not_supported",
                german ? "Dieser Baustein nimmt keine Upgrades." : "This block does not accept upgrades.");
        out.accept("message." + Vectrum.MOD_ID + ".network_signal",
                german ? "Redstone-Netz #%s: %s Bausteine, %s Pull-/Push-Seiten, Signalst\u00e4rke %s"
                        : "Redstone network #%s: %s blocks, %s pull/push sides, signal strength %s");
        out.accept("command." + Vectrum.MOD_ID + ".signal_unsupported",
                german ? "%s: Dieser Baustein hat weder Upgrades noch ein Durchsatzlimit."
                        : "%s: This block has neither upgrades nor a throughput limit.");
        out.accept("command." + Vectrum.MOD_ID + ".port.role",
                german ? "%s, Seite %s: Rolle %s" : "%s, side %s: role %s");
        out.accept(Util.makeDescriptionId("block", ModBlocks.UNIVERSAL_PIPE.id()),
                "Universal Pipe");
        out.accept("type." + Vectrum.MOD_ID + ".item", german ? "Items" : "Items");
        out.accept("type." + Vectrum.MOD_ID + ".fluid", german ? "Fluide" : "Fluids");
        out.accept("type." + Vectrum.MOD_ID + ".energy", german ? "Energie" : "Energy");
        // Gas module (Mekanism)
        out.accept("type." + Vectrum.MOD_ID + ".gas", german ? "Gase" : "Gases");
        out.accept("block." + Vectrum.MOD_ID + ".gas_pipe", "Gas Pipe");
        // Source module (Ars Nouveau)
        out.accept("type." + Vectrum.MOD_ID + ".source", "Source");
        out.accept("block." + Vectrum.MOD_ID + ".source_pipe", "Source Pipe");
        // Heat module (Mekanism)
        out.accept("type." + Vectrum.MOD_ID + ".heat", german ? "W\u00e4rme" : "Heat");
        out.accept("block." + Vectrum.MOD_ID + ".heat_pipe", "Heat Pipe");
        out.accept("command." + Vectrum.MOD_ID + ".throughput.bad_type",
                german ? "\"%s\" gibt es bei %s nicht (item, fluid oder energy, je nach Baustein)."
                        : "\"%s\" is not available at %s (item, fluid or energy, depending on the block).");
        out.accept(Util.makeDescriptionId("block", ModBlocks.ITEM_ENDPOINT.id()),
                german ? "Item-Endpunkt" : "Item Endpoint");
        out.accept(Util.makeDescriptionId("item", ModItems.WRENCH.id()),
                german ? "Schraubenschl\u00fcssel" : "Wrench");
        out.accept(Util.makeDescriptionId("item", ModItems.UPGRADE_BASE.id()),
                german ? "Upgrade-Basis" : "Upgrade Base");
        out.accept(Util.makeDescriptionId("item", ModItems.DIAGNOSTIC_TOOL.id()),
                german ? "Diagnosewerkzeug" : "Diagnostic Tool");

        // Action bar messages
        out.accept("message." + Vectrum.MOD_ID + ".endpoint_mode",
                german ? "Seite %s: %s" : "Side %s: %s");
        out.accept("message." + Vectrum.MOD_ID + ".link_severed",
                german ? "Seite %s getrennt: die Leitungen laufen jetzt unabhängig nebeneinander."
                        : "Side %s severed: the lines now run independently next to each other.");
        out.accept("message." + Vectrum.MOD_ID + ".link_restored",
                german ? "Seite %s wieder verbunden." : "Side %s reconnected.");
        out.accept("message." + Vectrum.MOD_ID + ".network",
                german ? "Netz #%s: %s Bausteine, %s Pull-Seiten, %s Push-Seiten, Durchsatz %s %s pro \u00dcbergabe"
                        : "Network #%s: %s blocks, %s pull sides, %s push sides, throughput %s %s per transfer");
        out.accept("message." + Vectrum.MOD_ID + ".no_inventory",
                german ? "Hier ist kein Inventar angeschlossen." : "No inventory attached here.");
        out.accept("message." + Vectrum.MOD_ID + ".network_none",
                german ? "Dieser Baustein geh\u00f6rt zu keinem Netz." : "This block is not part of a network.");

        // Upgrades
        for (UpgradeType type : UpgradeType.VALUES) {
            if (type == UpgradeType.TIER || type == UpgradeType.BASE) {
                continue;
            }
            out.accept(Util.makeDescriptionId("item", ModItems.upgradeId(type)), upgradeName(type, german));
            out.accept(Util.makeDescriptionId("item", ModItems.upgradeId(type)) + ".tooltip",
                    upgradeTooltip(type, german));
        }
        String[] tierNamesDe = {"Eisen", "Gold", "Diamant", "Netherit"};
        String[] tierNamesEn = {"Iron", "Gold", "Diamond", "Netherite"};
        for (int tier = 1; tier <= UpgradeType.TIERS; tier++) {
            out.accept(Util.makeDescriptionId("item", ModItems.tierId(tier)),
                    (german ? tierNamesDe : tierNamesEn)[tier - 1] + (german ? "-Upgrade" : " Upgrade"));
            out.accept(Util.makeDescriptionId("item", ModItems.tierId(tier)) + ".tooltip", german
                    ? "Leistungs-Upgrade, Stufe " + tier + " von 4: mehr pro \u00dcbergabe, k\u00fcrzere Pausen, bei Items mehr Sorten. Strom l\u00e4uft immer jeden Tick."
                    : "Performance upgrade, tier " + tier + " of 4: more per transfer, shorter pauses, more item types. Energy always moves every tick.");
        }
        String[] retiredDe = {"Durchsatz", "Tempo", "Sorten"};
        String[] retiredEn = {"Throughput", "Speed", "Types"};
        for (int i = 0; i < ModItems.RETIRED.size(); i++) {
            out.accept(Util.makeDescriptionId("item", ModItems.RETIRED.get(i).id()), german
                    ? retiredDe[i] + "-Upgrade (veraltet, in der Werkbank wird eine Upgrade Base daraus)"
                    : retiredEn[i] + " Upgrade (retired, turns into an upgrade base in the crafting table)");
        }
        out.accept("item." + Vectrum.MOD_ID + ".upgrade.tier", german
                ? "Eines pro Seite, ersetzt Durchsatz, Tempo und Sorten" : "One per side, replaces throughput, speed and types");
        out.accept("message." + Vectrum.MOD_ID + ".upgrade_tier_taken", german
                ? "Hier steckt schon ein Leistungs-Upgrade (oder alte Upgrade Bases). Nimm sie zuerst heraus."
                : "A performance upgrade (or leftover upgrade bases) is already in here. Take it out first.");
        out.accept("message." + Vectrum.MOD_ID + ".upgrade_tier_added",
                german ? "%s eingesetzt" : "%s installed");
        out.accept("item." + Vectrum.MOD_ID + ".upgrade.max",
                german ? "H\u00f6chstens %s pro Baustein" : "Up to %s per block");
        out.accept("message." + Vectrum.MOD_ID + ".upgrade_added",
                german ? "%s eingesetzt (%s von %s)" : "%s installed (%s of %s)");
        out.accept("message." + Vectrum.MOD_ID + ".upgrade_full",
                german ? "%s: Es passen nicht mehr als %s hinein." : "%s: at most %s fit in here.");
        out.accept("message." + Vectrum.MOD_ID + ".upgrade_needs_port",
                german ? "Upgrades brauchen ein angeschlossenes Inventar." : "Upgrades need a connected inventory.");
        out.accept("message." + Vectrum.MOD_ID + ".upgrades_removed",
                german ? "%s Upgrades herausgenommen." : "Removed %s upgrades.");
        out.accept("message." + Vectrum.MOD_ID + ".upgrades_none",
                german ? "Hier stecken keine Upgrades." : "There are no upgrades installed here.");
        out.accept("command." + Vectrum.MOD_ID + ".upgrade.none", german ? "keine" : "none");
        out.accept("command." + Vectrum.MOD_ID + ".upgrade.show",
                german ? "Upgrades bei %s: %s" : "Upgrades at %s: %s");
        out.accept("command." + Vectrum.MOD_ID + ".upgrade.changed",
                german ? "Bei %s: %s jetzt %s von %s" : "At %s: %s now %s of %s");
        out.accept("command." + Vectrum.MOD_ID + ".upgrade.side_needed",
                german ? "Bei %s fehlt die Seite: /vectrum upgrade <pos> <seite> ..." : "Missing side for %s: /vectrum upgrade <pos> <side> ...");
        out.accept("command." + Vectrum.MOD_ID + ".upgrade.cleared",
                german ? "Alle Upgrades bei %s entfernt" : "Removed all upgrades at %s");
        out.accept("command." + Vectrum.MOD_ID + ".upgrade.unknown_type",
                german ? "\"%s\" ist keine Upgrade-Sorte (throughput, speed, types, smart, channel, dimension)."
                        : "\"%s\" is not an upgrade type (throughput, speed, types, smart, channel, dimension).");
        out.accept("message." + Vectrum.MOD_ID + ".upgrade_wireless_only",
                german ? "%s passt nur in den Wireless Transporter." : "%s only fits the wireless transporter.");
        out.accept("command." + Vectrum.MOD_ID + ".upgrade.wireless_only",
                german ? "Bei %s: Dieses Upgrade passt hier nicht." : "At %s: this upgrade does not fit here.");
        out.accept("command." + Vectrum.MOD_ID + ".upgrade.not_for_wireless",
                german ? "Bei %s: Der Wireless Transporter nimmt nur Smart-, Kanal- und Dimensions-Upgrades." : "At %s: the wireless transporter only accepts smart, channel and dimension upgrades.");
        out.accept("command." + Vectrum.MOD_ID + ".port.locked",
                german ? "Bei %s fehlt das Upgrade \"%s\". Erst einsetzen, dann einstellen."
                        : "Block at %s needs the \"%s\" upgrade first.");
        out.accept("command." + Vectrum.MOD_ID + ".port.inactive",
                german ? "Hinweis: Gespeicherte Priorit\u00e4t oder Filter wirken erst, wenn das passende Upgrade steckt."
                        : "Note: stored priority or filter only take effect once the matching upgrade is installed.");

        // Units
        out.accept("unit." + Vectrum.MOD_ID + ".item", german ? "Items" : "items");
        out.accept("unit." + Vectrum.MOD_ID + ".fluid", "mB");
        out.accept("unit." + Vectrum.MOD_ID + ".energy", "FE");
        out.accept("unit." + Vectrum.MOD_ID + ".gas", "mB");
        out.accept("unit." + Vectrum.MOD_ID + ".source", "Source");
        out.accept("unit." + Vectrum.MOD_ID + ".heat", german ? "W\u00e4rme" : "heat");

        // Commands
        out.accept("command." + Vectrum.MOD_ID + ".throughput.show",
                german ? "Durchsatzlimit bei %s: %s pro \u00dcbergabe" : "Throughput limit at %s: %s per transfer");
        out.accept("command." + Vectrum.MOD_ID + ".throughput.set",
                german ? "Durchsatzlimit bei %s auf %s gesetzt" : "Set throughput limit at %s to %s");
        out.accept("command." + Vectrum.MOD_ID + ".throughput.reset",
                german ? "Durchsatzlimit bei %s zur\u00fcckgesetzt (jetzt %s)" : "Reset throughput limit at %s (now %s)");
        out.accept("command." + Vectrum.MOD_ID + ".port.show",
                german ? "Anschluss bei %s, Seite %s: Priorit\u00e4t %s, Verteilung %s, Filter: %s"
                        : "Port at %s, side %s: priority %s, distribution %s, filter: %s");
        out.accept("command." + Vectrum.MOD_ID + ".port.priority",
                german ? "Priorit\u00e4t bei %s, Seite %s auf %s gesetzt" : "Set priority at %s, side %s to %s");
        out.accept("command." + Vectrum.MOD_ID + ".port.mode",
                german ? "Verteilung bei %s, Seite %s: %s" : "Distribution at %s, side %s: %s");
        out.accept("command." + Vectrum.MOD_ID + ".port.filter",
                german ? "Filter bei %s, Seite %s ge\u00e4ndert: %s" : "Changed filter at %s, side %s: %s");
        out.accept("command." + Vectrum.MOD_ID + ".port.reset",
                german ? "Einstellungen bei %s, Seite %s zur\u00fcckgesetzt" : "Reset settings at %s, side %s");
        out.accept("command." + Vectrum.MOD_ID + ".port.unknown_resource",
                german ? "\"%s\" ist weder ein bekanntes Item, Fluid noch Gas (Gase nur mit Mekanism)."
                        : "\"%s\" is not a known item, fluid or gas (gases need Mekanism).");
        out.accept("command." + Vectrum.MOD_ID + ".port.bad_side",
                german ? "\"%s\" ist keine Seite (down, up, north, south, west, east)."
                        : "\"%s\" is not a side (down, up, north, south, west, east).");

        // Distribution modes and filter descriptions
        out.accept("distribution." + Vectrum.MOD_ID + ".sequential",
                german ? "der Reihe nach (erstes Ziel zuerst f\u00fcllen)" : "sequential (fill the first target first)");
        out.accept("distribution." + Vectrum.MOD_ID + ".round_robin",
                german ? "reihum (abwechselnd)" : "round robin (take turns)");
        out.accept("distribution." + Vectrum.MOD_ID + ".balanced",
                german ? "ausgleichen (leerere Ziele bekommen mehr)" : "balanced (emptier targets get more)");
        out.accept("filter." + Vectrum.MOD_ID + ".none", german ? "keiner (alles passt)" : "none (everything passes)");
        out.accept("filter." + Vectrum.MOD_ID + ".whitelist", german ? "nur %s" : "only %s");
        out.accept("filter." + Vectrum.MOD_ID + ".blacklist", german ? "alles au\u00dfer %s" : "everything except %s");
        out.accept("filter." + Vectrum.MOD_ID + ".empty_whitelist_hint",
                german ? "Positivliste (leer, alles passt)" : "whitelist (empty, everything passes)");
        out.accept("filter." + Vectrum.MOD_ID + ".empty_blacklist_hint",
                german ? "Negativliste (leer, alles passt)" : "blacklist (empty, everything passes)");

        out.accept("command." + Vectrum.MOD_ID + ".not_a_network_block",
                german ? "Bei %s steht kein Kabel oder Endpunkt." : "There is no cable or endpoint at %s.");

        // Side names and roles
        out.accept("direction." + Vectrum.MOD_ID + ".down", german ? "unten" : "bottom");
        out.accept("direction." + Vectrum.MOD_ID + ".up", german ? "oben" : "top");
        out.accept("direction." + Vectrum.MOD_ID + ".north", german ? "Nord" : "north");
        out.accept("direction." + Vectrum.MOD_ID + ".south", german ? "S\u00fcd" : "south");
        out.accept("direction." + Vectrum.MOD_ID + ".west", german ? "West" : "west");
        out.accept("direction." + Vectrum.MOD_ID + ".east", german ? "Ost" : "east");
        out.accept("mode." + Vectrum.MOD_ID + ".off", german ? "Aus" : "Off");
        out.accept("mode." + Vectrum.MOD_ID + ".in", german ? "Push (steckt in den Block)" : "Push (puts into the block)");
        out.accept("mode." + Vectrum.MOD_ID + ".in_signal", german ? "Push (gibt das Signal an den Block)" : "Push (gives the signal to the block)");
        out.accept("mode." + Vectrum.MOD_ID + ".out_signal", german ? "Pull (liest das Signal vom Block)" : "Pull (reads the signal from the block)");
        out.accept("mode." + Vectrum.MOD_ID + ".out", german ? "Pull (nimmt aus dem Block)" : "Pull (takes out of the block)");
        out.accept("mode." + Vectrum.MOD_ID + ".both", german ? "Push & Pull (gibt und nimmt Energie)" : "Push & Pull (gives and takes energy)");
        diagnosis(out, german);
        gui(out, german);
    }

    private static void gui(BiConsumer<String, String> out, boolean german) {
        String prefix = "gui." + Vectrum.MOD_ID + ".";
        // Pipe screen
        out.accept(prefix + "pipe.mode", "Mode");
        out.accept(prefix + "pipe.side", german ? "Seite" : "Side");
        out.accept(prefix + "pipe.send", german ? "Senden" : "Send");
        out.accept(prefix + "pipe.receive", german ? "Empfangen" : "Receive");
        out.accept(prefix + "pipe.tip.send", german
                ? "Dieser Kanal sendet: Er nimmt aus dem Block an dieser Seite (oder liefert die Waren des Kabelnetzes dort) und gibt sie an alle Wireless Transporter in einem gemeinsamen Netz weiter."
                : "This channel sends: it takes from the block at this side (or passes on the goods of the cable network there) and gives them to every wireless transporter in a shared network.");
        out.accept(prefix + "pipe.tip.receive", german
                ? "Dieser Kanal empf\u00e4ngt: Der Block an dieser Seite (oder das Kabelnetz dort) bekommt, was andere Transporter in einem gemeinsamen Netz senden."
                : "This channel receives: the block at this side (or the cable network there) gets what other transporters in a shared network send.");
        out.accept(prefix + "networks", german ? "Netzwerke" : "Networks");
        out.accept(prefix + "networks.button", german ? "Netze" : "Nets");
        out.accept(prefix + "networks.kind_transporter", german ? "Transporter" : "transporter");
        out.accept(prefix + "networks.kind_coder", "Coder");
        out.accept("command." + Vectrum.MOD_ID + ".network.wrong_kind", german
                ? "Netz %s hat die falsche Art: Transporter nutzen Transporter-Netze, Coder nutzen Coder-Netze."
                : "Network %s is of the wrong kind: transporters use transporter networks, coders use coder networks.");
        out.accept(prefix + "networks.private", german ? "privat" : "private");
        out.accept(prefix + "networks.public", german ? "\u00f6ffentlich" : "public");
        out.accept(prefix + "networks.tag_private", german ? "privat" : "priv.");
        out.accept(prefix + "networks.tag_public", german ? "\u00f6ff." : "pub.");
        out.accept(prefix + "networks.search", german ? "Suchen" : "Search");
        out.accept(prefix + "networks.name", "Name");
        out.accept(prefix + "networks.name_hint", german ? "Name (darf leer sein)" : "Name (may be empty)");
        out.accept(prefix + "networks.new", german ? "+ Neu" : "+ New");
        out.accept(prefix + "networks.create", german ? "Neues Netzwerk" : "New network");
        out.accept(prefix + "networks.edit", german ? "Netzwerk bearbeiten" : "Edit network");
        out.accept(prefix + "networks.make", german ? "Anlegen" : "Create");
        out.accept(prefix + "networks.save", german ? "Speichern" : "Save");
        out.accept(prefix + "networks.delete", german ? "L\u00f6schen" : "Delete");
        out.accept(prefix + "networks.delete_sure", german ? "Sicher?" : "Sure?");
        out.accept(prefix + "networks.cancel", german ? "Abbrechen" : "Cancel");
        out.accept(prefix + "networks.is_public", german ? "\u00d6ffentlich: jeder kann es w\u00e4hlen" : "Public: anyone can choose it");
        out.accept(prefix + "networks.is_private", german ? "Privat: nur du" : "Private: only you");
        out.accept(prefix + "networks.none", german ? "Keine Netzwerke gefunden." : "No networks found.");
        out.accept(prefix + "networks.tip.button", german
                ? "Netzwerke dieses Blocks. Bl\u00f6cke mit einem gemeinsamen Netzwerk erreichen sich."
                : "Networks of this block. Blocks that share a network reach each other.");
        out.accept(prefix + "networks.tip.new", german
                ? "Neues Netzwerk anlegen; dieser Block tritt ihm gleich bei."
                : "Create a network; this block joins it at once.");
        out.accept(prefix + "networks.tip.edit", german
                ? "Name und Sichtbarkeit \u00e4ndern oder das Netzwerk l\u00f6schen (nur der Besitzer)."
                : "Change the name and visibility or delete the network (owner only).");
        out.accept(prefix + "networks.tip.public", german
                ? "\u00d6ffentlich: Jeder Spieler sieht das Netzwerk und kann es f\u00fcr seine Bl\u00f6cke w\u00e4hlen. Klick wechselt."
                : "Public: every player sees the network and can choose it for their blocks. Click to switch.");
        out.accept(prefix + "networks.tip.private", german
                ? "Privat: Nur du siehst das Netzwerk und kannst es w\u00e4hlen. Klick wechselt."
                : "Private: only you see the network and can choose it. Click to switch.");
        out.accept(prefix + "networks.tip.row_public", german ? "\u00d6ffentlich" : "Public");
        out.accept(prefix + "networks.tip.row_private", german ? "Privat" : "Private");
        out.accept(prefix + "networks.tip.owner", german ? "Besitzer: %s" : "Owner: %s");
        out.accept(prefix + "networks.tip.members", german ? "Bl\u00f6cke im Netzwerk: %s" : "Blocks in the network: %s");
        out.accept(prefix + "networks.tip.join", german ? "Klick: beitreten" : "Click: join");
        out.accept(prefix + "networks.tip.leave", german ? "Klick: verlassen" : "Click: leave");
        out.accept(prefix + "networks.tip.right_click", german ? "Rechtsklick: bearbeiten" : "Right click: edit");
        out.accept(prefix + "pipe.type", german ? "Typ" : "Type");
        out.accept(prefix + "pipe.type.auto", "Auto");
        out.accept(prefix + "pipe.type.item", "Item");
        out.accept(prefix + "pipe.type.fluid", german ? "Fl\u00fcssig" : "Fluid");
        out.accept(prefix + "pipe.type.energy", german ? "Energie" : "Energy");
        out.accept(prefix + "pipe.type.gas", "Gas");
        out.accept(prefix + "pipe.type.source", german ? "Quelle" : "Source");
        out.accept(prefix + "pipe.type.heat", german ? "W\u00e4rme" : "Heat");
        out.accept(prefix + "pipe.tip.type", german
                ? "Ressourcentyp dieses Kanals: %s. Linksklick: n\u00e4chster Typ, Rechtsklick: vorheriger. Auto nimmt den ersten Typ, den der angrenzende Block anbietet."
                : "Resource type of this channel: %s. Left click: next type, right click: previous. Auto takes the first type the neighbouring block offers.");
        out.accept(prefix + "pipe.tip.type_auto", german
                ? "Typ: Auto, zurzeit %s. Linksklick: n\u00e4chster Typ, Rechtsklick: vorheriger. Auto nimmt den ersten Typ, den der angrenzende Block anbietet."
                : "Type: auto, currently %s. Left click: next type, right click: previous. Auto takes the first type the neighbouring block offers.");
        out.accept(prefix + "pipe.quantity", german ? "Menge" : "Quantity");
        out.accept(prefix + "pipe.delay", german ? "Takt" : "Delay");
        out.accept(prefix + "pipe.priority", german ? "Prio." : "Priority");
        out.accept(prefix + "pipe.settings", german ? "Erweiterte Einstellungen" : "Advanced settings");
        out.accept(prefix + "pipe.advanced", german ? "Erweiterte Einstellungen" : "Advanced settings");
        out.accept(prefix + "pipe.distribution", german ? "Verteilung" : "Distribution");
        out.accept(prefix + "pipe.back", german ? "Zur\u00fcck" : "Back");
        out.accept(prefix + "pipe.pull", "Pull");
        out.accept(prefix + "pipe.push", "Push");
        out.accept(prefix + "pipe.both", german ? "Beides" : "Both");
        out.accept(prefix + "pipe.on", german ? "An" : "On");
        out.accept(prefix + "pipe.off", german ? "Aus" : "Off");
        out.accept(prefix + "pipe.channel", german ? "Kanal %s" : "Channel %s");
        out.accept(prefix + "pipe.face.auto", "Auto");
        out.accept(prefix + "pipe.face.down", german ? "Unten" : "Down");
        out.accept(prefix + "pipe.face.up", german ? "Oben" : "Up");
        out.accept(prefix + "pipe.face.north", german ? "Nord" : "North");
        out.accept(prefix + "pipe.face.south", german ? "S\u00fcd" : "South");
        out.accept(prefix + "pipe.face.west", "West");
        out.accept(prefix + "pipe.face.east", german ? "Ost" : "East");
        out.accept(prefix + "pipe.entry.white", german ? "Whitelist" : "Whitelist");
        out.accept(prefix + "pipe.entry.black", german ? "Blacklist" : "Blacklist");
        out.accept(prefix + "pipe.entry.hint", german ? "Linksklick: Whitelist/Blacklist wechseln. Rechtsklick: entfernen."
                : "Left click: switch whitelist/blacklist. Right click: remove.");
        out.accept(prefix + "pipe.tip.filter_add", german
                ? "Eintrag hinzuf\u00fcgen: mit einem Item in der Hand klicken oder mit leerer Hand klicken und eine ID eintippen (z. B. mekanism:hydrogen)."
                : "Add an entry: click with an item in hand, or click with an empty hand and type an id (for example mekanism:hydrogen).");
        out.accept(prefix + "pipe.tip.filter_id", german ? "Ressourcen-ID, Enter best\u00e4tigt, Esc bricht ab."
                : "Resource id; Enter confirms, Esc cancels.");
        out.accept(prefix + "pipe.tip.power", german ? "Schaltet diesen Kanal an oder aus." : "Switches this channel on or off.");
        out.accept(prefix + "pipe.tip.access", german
                ? "Seite des angrenzenden Blocks, auf der das Kabel arbeitet. Auto: die Seite, die zum Kabel zeigt. Linksklick: n\u00e4chste Seite, Rechtsklick: vorherige."
                : "Face of the neighbouring block the cable works on. Auto: the face towards the cable. Left click: next face, right click: previous.");
        out.accept(prefix + "pipe.tip.quantity", german ? "Menge pro Durchgang: %2$s. Mit den Upgrades h\u00f6chstens %1$s. " + CLICK_HINT_DE
                : "Amount per transfer: %2$s. At most %1$s with the installed upgrades. " + CLICK_HINT_EN);
        out.accept(prefix + "pipe.tip.delay", german
                ? "Zeit zwischen zwei Durchg\u00e4ngen: %2$s Ticks. Die Schritte gelten in der gew\u00e4hlten Einheit (t = Ticks, s = Sekunden, m = Minuten). Mit den Upgrades mindestens %1$s Ticks. " + CLICK_HINT_DE
                : "Time between two transfers: %2$s ticks. Steps count in the chosen unit (t = ticks, s = seconds, m = minutes). At least %1$s ticks with the installed upgrades. " + CLICK_HINT_EN);
        out.accept(prefix + "pipe.tip.unit", german ? "Wechselt die Einheit: Ticks, Sekunden, Minuten. Rechtsklick wechselt r\u00fcckw\u00e4rts."
                : "Switches the unit: ticks, seconds, minutes. Right click goes backwards.");
        out.accept(prefix + "side", german ? "Seite: %s" : "Side: %s");
        out.accept(prefix + "probe_side", german ? "Seite %s: %s" : "Side %s: %s");
        out.accept(prefix + "role.off", german ? "Aus" : "Off");
        out.accept(prefix + "role.in", "Push");
        out.accept(prefix + "role.out", "Pull");
        out.accept(prefix + "role.both", "Push & Pull");
        out.accept(prefix + "role", german ? "Rolle: %s" : "Role: %s");
        out.accept(prefix + "distribution", german ? "Verteilung: %s" : "Distribution: %s");
        out.accept(prefix + "distribution.sequential", german ? "Der Reihe nach" : "Sequential");
        out.accept(prefix + "distribution.round_robin", german ? "Abwechselnd" : "Round robin");
        out.accept(prefix + "distribution.balanced", german ? "Ausgeglichen" : "Balanced");
        out.accept(prefix + "priority", german ? "Priorit\u00e4t: %s" : "Priority: %s");
        out.accept(prefix + "filter", german ? "Filter" : "Filter");
        out.accept(prefix + "whitelist", german ? "Whitelist" : "Whitelist");
        out.accept(prefix + "blacklist", german ? "Blacklist" : "Blacklist");
        out.accept(prefix + "filter_count", german ? "%s (%s)" : "%s (%s)");
        out.accept(prefix + "clear", german ? "Leeren" : "Clear");
        out.accept(prefix + "copy", german ? "Kopieren" : "Copy");
        out.accept(prefix + "paste", german ? "Einf\u00fcgen" : "Paste");
        out.accept(prefix + "no_upgrades", german ? "Keine Upgrades eingebaut" : "No upgrades installed");
        out.accept(prefix + "upgrade_count", german ? "%s von %s eingebaut" : "%s of %s installed");
        out.accept(prefix + "signal", german ? "Signalst\u00e4rke: %s" : "Signal strength: %s");
        out.accept(prefix + "rate", german ? "%s: %s %s/s" : "%s: %s %s/s");
        out.accept(prefix + "rate_short", german ? "(%s %s/s)" : "(%s %s/s)");
        out.accept(prefix + "rate_limit", german ? "%s: %s von %s %s/s" : "%s: %s of %s %s/s");
        out.accept(prefix + "limit", german ? "Limit: %s pro Transfer, ein Transfer alle %s Ticks" : "Limit: %s per transfer, one transfer every %s ticks");
        out.accept(prefix + "limit_unlimited", german ? "Kein Limit pro Transfer" : "No limit per transfer");
        out.accept(prefix + "max_types", german ? "Item-Sorten pro Transfer: %s" : "Item types per transfer: %s");
        out.accept(prefix + "no_storage", german ? "An dieser Seite h\u00e4ngt kein Lager." : "No storage next to this side.");
        out.accept(prefix + "coder_hint", german ? "Coder, die \u00fcber Netzwerkkabel verbunden sind und ein gemeinsames Netz haben, teilen sich ihre Transportnetze. Ohne Netzwerkkabel tut ein Coder nichts." : "Coders joined by network cables that share a network couple their transport networks. A coder without a network cable does nothing.");
        out.accept(prefix + "tip.role", german ? "Klick wechselt: Pull, Push, Aus." : "Click to cycle: pull, push, off.");
        out.accept(prefix + "tip.distribution", german ? "Klick \u00e4ndert, wie die Ziele bedient werden." : "Click to change how targets are served.");
        out.accept(prefix + "tip.filter_type", german ? "Klick wechselt zwischen Whitelist und Blacklist." : "Click to switch between whitelist and blacklist.");
        out.accept(prefix + "tip.clear", german ? "Entfernt alle Filtereintr\u00e4ge." : "Removes all filter entries.");
        out.accept(prefix + "tip.side", german ? "Wechselt zu einer anderen Seite." : "Switch to another side.");
        out.accept(prefix + "tip.copy", german ? "Kopiert die Einstellungen dieser Seite." : "Copies the settings of this side.");
        out.accept(prefix + "tip.paste", german ? "Wendet die kopierten Einstellungen an." : "Applies the copied settings.");
        out.accept(prefix + "upgrades", german ? "Upgrades" : "Upgrades");
        out.accept(prefix + "tip.upgrade_slot", german ? "Gilt nur f\u00fcr diese Anschlussstelle. Maximal %s." : "Applies to this port only. At most %s.");
        out.accept(prefix + "redstone", german ? "Redstone: %s" : "Redstone: %s");
        out.accept(prefix + "redstone.ignore", german ? "Ignorieren" : "Ignore");
        out.accept(prefix + "redstone.high", german ? "Mit Signal" : "With signal");
        out.accept(prefix + "redstone.low", german ? "Ohne Signal" : "Without signal");
        out.accept(prefix + "tip.redstone", german ? "Klick wechselt: Ignorieren, mit Signal, ohne Signal. Gilt f\u00fcr diese Anschlussstelle." : "Click to cycle: ignore, with signal, without signal. Applies to this port.");
        out.accept(prefix + "priority_label", german ? "Priorit\u00e4t" : "Priority");
        out.accept(prefix + "tip.priority", german ? "Zahl von -99999 bis 99999. Ziele mit h\u00f6herer Zahl werden zuerst bedient. " + CLICK_HINT_DE : "A number from -99999 to 99999. Targets with a higher number are served first. " + CLICK_HINT_EN);
        out.accept(prefix + "tip.name", german ? "Name dieser Anschlussstelle. Leer lassen f\u00fcr den Standardnamen." : "Name of this port. Leave empty for the default name.");
        out.accept(prefix + "tip.role_set", german ? "Pull nimmt aus dem Block, Push gibt in den Block, Aus schaltet die Seite ab." : "Pull takes out of the block, push puts into it, off switches the side off.");
        out.accept(prefix + "tip.role_set_energy", german ? "Push & Pull gibt und nimmt Energie, Pull nimmt nur, Aus schaltet die Seite ab." : "Push & Pull gives and takes energy, pull only takes, off switches the side off.");
        out.accept(prefix + "advanced", german ? "Erweiterte Einstellungen" : "Advanced settings");
        out.accept(prefix + "advanced_empty", german ? "Hier gibt es noch keine Einstellungen." : "There are no settings here yet.");
        out.accept(prefix + "back", german ? "Zur\u00fcck" : "Back");
        out.accept(prefix + "network", german ? "Netz: %s Quellen, %s Ziele" : "Network: %s sources, %s targets");
        out.accept(prefix + "tip.filter_slot", german ? "Mit einem Item klicken (Eimer f\u00fcr ein Fluid), um es hinzuzuf\u00fcgen. Mit leerer Hand auf einen Eintrag klicken, um ihn zu entfernen." : "Click with an item (a bucket for a fluid) to add it. Click an entry with an empty hand to remove it.");
    }

    private static void diagnosis(BiConsumer<String, String> out, boolean german) {
        String prefix = "diagnosis." + Vectrum.MOD_ID + ".";
        out.accept(prefix + "flowing", german ? "Es flie\u00dft" : "Flowing");
        out.accept(prefix + "idle", german ? "Bereit (nichts zu bewegen)" : "Ready (nothing to move)");
        out.accept(prefix + "no_network", german ? "Kein Netzwerk" : "Not in a network");
        out.accept(prefix + "side_off", german ? "Seite ist aus" : "Side is off");
        out.accept(prefix + "no_target", german ? "Kein Ziel" : "No target");
        out.accept(prefix + "no_source", german ? "Keine Quelle" : "No source");
        out.accept(prefix + "no_receiver", german ? "Kein Empf\u00e4nger" : "No receiver");
        out.accept(prefix + "dimension_locked", german
                ? "Empf\u00e4nger in anderen Dimensionen brauchen das Dimensions-Upgrade an beiden Enden"
                : "Receivers in other dimensions need the dimension upgrade at both ends");
        out.accept(prefix + "source_empty", german ? "Quelle ist leer" : "Source is empty");
        out.accept(prefix + "source_refuses", german
                ? "Quelle hat Inhalt, gibt auf dieser Seite aber nichts her (Seiteneinstellung des Blocks pr\u00fcfen)"
                : "Source holds goods but gives none on this side (check the side configuration of the block)");
        out.accept(prefix + "target_full", german ? "Ziel ist voll" : "Target is full");
        out.accept(prefix + "filter_blocks_all", german ? "Filter blockiert alles" : "Filter blocks everything");
        out.accept(prefix + "target_unloaded", german ? "Ziel in nicht geladenem Chunk" : "Target in an unloaded chunk");
        out.accept(prefix + "limit_reached", german ? "Durchsatzlimit erreicht" : "Throughput limit reached");
        out.accept(prefix + "receives_push", german ? "Nachbar schiebt Energie selbst ins Kabel"
                : "Neighbour pushes energy into the cable itself");
        out.accept("message." + Vectrum.MOD_ID + ".diagnosis_side", german ? "Seite %s (%s):" : "Side %s (%s):");
        out.accept("message." + Vectrum.MOD_ID + ".diagnosis_none",
                german ? "An dieser Seite h\u00e4ngt kein Lager." : "No storage is attached to this side.");
        out.accept("message." + Vectrum.MOD_ID + ".diagnosis_wireless", german ? "Wireless Transporter:" : "Wireless transporter:");
    }

    private static String upgradeName(UpgradeType type, boolean german) {
        return switch (type) {
            case TIER, BASE -> "";
            case DIMENSION -> german ? "Dimensions-Upgrade" : "Dimension Upgrade";
            case SMART -> german ? "Intelligentes Upgrade" : "Smart Upgrade";
            case CHANNEL -> german ? "Kanal-Upgrade" : "Channel Upgrade";
        };
    }

    private static String upgradeTooltip(UpgradeType type, boolean german) {
        return switch (type) {
            case TIER, BASE -> "";
            case DIMENSION -> german ? "Wireless Transporter: erlaubt Verbindungen in andere Dimensionen (beide Seiten brauchen es). Schleichen + Rechtsklick nimmt es heraus."
                    : "Wireless transporter: allows links to other dimensions (both ends need it). Sneak + right click removes it.";
            case SMART -> german ? "Schaltet Filter, Priorit\u00e4t, Seite, Redstone, Kopieren und Einf\u00fcgen und die erweiterten Einstellungen frei (nur ein Upgrade; nicht f\u00fcr das Energiekabel)."
                    : "Unlocks filter, priority, side, redstone, copy and paste and the advanced settings (one per side; not for the energy cable).";
            case CHANNEL -> german ? "Schaltet einen weiteren Kanal frei (bis zu acht Upgrades, neun Kan\u00e4le)."
                    : "Unlocks one more channel (up to eight upgrades, nine channels).";
        };
    }

    @Override
    public String getName() {
        return "Vectrum Languages: " + locale;
    }
}
