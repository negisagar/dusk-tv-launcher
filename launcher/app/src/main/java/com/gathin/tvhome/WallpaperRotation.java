package com.gathin.tvhome;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

final class WallpaperRotation {
    /** Playback orders persisted in config.json (wallpaper_order). */
    static final String ORDER_SEQUENTIAL = "sequential";
    static final String ORDER_SHUFFLE = "shuffle";

    static boolean validOrder(String order) {
        return ORDER_SEQUENTIAL.equals(order) || ORDER_SHUFFLE.equals(order);
    }

    static List<File> images(File directory) {
        List<File> result = new ArrayList<>();
        File[] entries = directory == null ? null : directory.listFiles();
        if (entries == null) return result;
        Arrays.sort(entries, Comparator.comparing(File::getName));
        for (File entry : entries) {
            String name = entry.getName().toLowerCase(Locale.ROOT);
            if (entry.isFile() && entry.length() > 0 && entry.length() <= 10 * 1024 * 1024
                    && (name.endsWith(".jpg") || name.endsWith(".jpeg")
                    || name.endsWith(".png") || name.endsWith(".webp"))) {
                result.add(entry);
                if (result.size() == 100) break;
            }
        }
        return result;
    }

    static File find(List<File> images, String name) {
        for (File image : images) if (image.getName().equals(name)) return image;
        return null;
    }

    /** The on-TV choice (Launcher settings, Wallpaper) that turns the wallpaper off. */
    static final String CHOICE_NONE = "none";
    /** The on-TV choice that skips live videos and rotates through the scenic still collection. */
    static final String CHOICE_SCENIC = "scenic_auto";

    static List<File> videos(File directory) {
        List<File> result = new ArrayList<>();
        File[] entries = directory == null ? null : directory.listFiles();
        if (entries == null) return result;
        Arrays.sort(entries, Comparator.comparing(File::getName));
        for (File entry : entries) {
            String name = entry.getName().toLowerCase(Locale.ROOT);
            if (entry.isFile() && entry.length() >= 1024 && entry.length() <= 100L * 1024 * 1024
                    && name.endsWith(".mp4")) {
                result.add(entry);
                if (result.size() == 50) break;
            }
        }
        return result;
    }

    static List<File> chosenVideos(List<File> collection, File single, String choice) {
        if (choice == null) return null;
        if (CHOICE_NONE.equals(choice) || CHOICE_SCENIC.equals(choice)) return Collections.emptyList();
        if (!choice.toLowerCase(Locale.ROOT).endsWith(".mp4")) return Collections.emptyList();
        File picked = find(collection, choice);
        if (picked == null && single != null && choice.equals(single.getName())) picked = single;
        return picked == null ? null : Collections.singletonList(picked);
    }

    static String baseName(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    static String friendlyName(String filename) {
        if (filename == null || filename.isEmpty()) return "";
        switch (filename) {
            case "01-leaves.mp4": return "Sunlight Leaves";
            case "02-aquarium.mp4": return "Arowana Aquarium";
            case "03-ducks.mp4": return "Stream Ducks";
            case "04-cat.mp4": return "Sleepy Black Cat";
            case "05-sakura.mp4": return "Sakura Night";
            case "06-underwater.mp4": return "Underwater Light";
            case "07-afternoon.mp4": return "Afternoon Window";
            case "08-sabrina-kiss.mp4": return "Sabrina Kiss";
            case "09-zombie-invasion.mp4": return "Zombie Invasion";
            case "10-ocean-waves.mp4": return "Dark Ocean Waves";
            case "11-ocean-moon-car.mp4": return "Ocean Moon Car";
            case "12-black-hole.mp4": return "Black Hole Singularity";
            case "13-tokyo-reflections.mp4": return "Tokyo Rain Reflections";
            case "14-tokyo-midnight.mp4": return "Tokyo Midnight Rain";
            case "15-midnight-tram.mp4": return "Midnight Tram";
            case "16-warrior-rain.mp4": return "Warrior in the Rain";
            case "17-lofi-fireworks.mp4": return "Lofi Night Fireworks";
            case "18-vice-sunset.mp4": return "Vice City Horizon";
            case "19-evo-turbo.mp4": return "Evo Turbo Nights";
            case "20-Obito-Uchiha.mp4": return "Obito Uchiha";
            case "21-Spider-Man.mp4": return "Spider-Man";
            case "22-Sonic-and-Tails.mp4": return "Sonic and Tails";
            case "23-Baby-Groot.mp4": return "Baby Groot";
            case "24-Gas-Station.mp4": return "Midnight Gas Station";
            case "25-Interstellar.mp4": return "Interstellar";
            case "26-Pikachu.mp4": return "Pikachu";
            case "27-Doctor-Doom-in-Smoke.mp4": return "Doctor Doom in Smoke";
            case "28-Liquid-Silver.mp4": return "Liquid Silver";
            case "29-Dog-Licking-Glass.mp4": return "Playful Dog";
            case "30-The-One-Ring.mp4": return "The One Ring";
            case "31-Crimson-Knight.mp4": return "Crimson Knight";
            case "32-Avengers-Doomsday.mp4": return "Avengers: Doomsday";
            case "33-Dancing-Cats.mp4": return "Dancing Cats on Bliss";
            default:
                String stem = baseName(filename).replaceFirst("^\\d+[-_ ]*", "")
                        .replace('-', ' ').replace('_', ' ').trim();
                if (stem.isEmpty()) return filename;
                return Character.toUpperCase(stem.charAt(0)) + stem.substring(1);
        }
    }

    /**
     * What an on-TV wallpaper choice puts on Home in place of the theme's rotation: null when the theme decides
     * (no choice, or a picture that is no longer there), an empty list for {@link #CHOICE_NONE}, or the one picture
     * chosen from the theme's collection or its single {@code single} wallpaper.
     */
    static List<File> chosen(List<File> collection, File single, String choice) {
        if (choice == null || CHOICE_SCENIC.equals(choice)) return null;
        if (CHOICE_NONE.equals(choice)) return Collections.emptyList();
        if (choice.toLowerCase(Locale.ROOT).endsWith(".mp4")) return null;
        File picked = find(collection, choice);
        if (picked == null && single != null && choice.equals(single.getName())) picked = single;
        return picked == null ? null : Collections.singletonList(picked);
    }

    static File pick(List<File> images, String previous, Random random) {
        List<File> candidates = new ArrayList<>(images);
        if (candidates.size() > 1) candidates.removeIf(image -> image.getName().equals(previous));
        return candidates.isEmpty() ? null : candidates.get(random.nextInt(candidates.size()));
    }

    /** Result of drawing the next entry from a persistent shuffle bag. */
    static final class BagPick {
        final File picked;
        final String remainingBag;

        BagPick(File picked, String remainingBag) {
            this.picked = picked;
            this.remainingBag = remainingBag;
        }
    }

    /**
     * Draws one item from a newline-delimited shuffle queue and reshuffles when empty so every
     * wallpaper in the collection is shown once per cycle without clustering on one item.
     */
    static BagPick pickFromBag(List<File> items, String previous, String savedBag, Random random) {
        if (items.isEmpty()) return new BagPick(null, "");
        if (items.size() == 1) return new BagPick(items.get(0), "");
        List<String> queue = new ArrayList<>();
        if (savedBag != null && !savedBag.isEmpty()) {
            for (String name : savedBag.split("\n")) {
                if (!name.isEmpty() && find(items, name) != null && !queue.contains(name)) {
                    queue.add(name);
                }
            }
        }
        while (queue.size() > 1 && queue.get(0).equals(previous)) {
            queue.remove(0);
        }
        if (queue.isEmpty() || (queue.size() == 1 && queue.get(0).equals(previous))) {
            queue.clear();
            for (File item : items) queue.add(item.getName());
            Collections.shuffle(queue, random);
            if (queue.size() > 1 && queue.get(0).equals(previous)) {
                int swap = 1 + random.nextInt(queue.size() - 1);
                String first = queue.get(0);
                queue.set(0, queue.get(swap));
                queue.set(swap, first);
            }
        }
        String chosenName = queue.remove(0);
        File chosen = find(items, chosenName);
        if (chosen == null) chosen = items.get(0);
        return new BagPick(chosen, String.join("\n", queue));
    }

    /**
     * The next picture in the sorted collection, wrapping to the first at the end. The list from
     * {@link #images(File)} is sorted by filename, so this is a stable order across restarts. A
     * previous name that is no longer in the collection starts again at the first picture.
     */
    static File next(List<File> images, String previous) {
        if (images.isEmpty()) return null;
        for (int i = 0; i < images.size(); i++) {
            if (images.get(i).getName().equals(previous)) {
                return images.get((i + 1) % images.size());
            }
        }
        return images.get(0);
    }

    /** Picks the next picture for {@code order}; an unknown order keeps the historical shuffle. */
    static File pick(List<File> images, String previous, String order, Random random) {
        return ORDER_SEQUENTIAL.equals(order) ? next(images, previous) : pick(images, previous, random);
    }

    static boolean due(long previous, long now, long interval) {
        // The minute tick is a Handler postDelayed, so it drifts by tens of milliseconds and often lands a few
        // hundred short of the interval. Compared exactly, that pass is skipped and the picture waits a whole
        // extra interval - a one-minute collection then changes every two. Two seconds of slack absorbs the
        // drift without letting a genuinely early call advance the picture.
        long slack = Math.min(2_000L, interval / 10);
        return interval > 0 && (previous == 0 || now < previous || now - previous >= interval - slack);
    }
}
