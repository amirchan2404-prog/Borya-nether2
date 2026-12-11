
package net.addon.boryanether;

import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MusicDiscItem;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class MineFindsDialogue {

    private record StreakKey(UUID borya, UUID player) {}
    private record Streak(String itemId, int count) {}
    private record BagKey(UUID borya, UUID player, String itemId, boolean repeat) {}

    private static final class PhraseBag {
        private List<Integer> order = List.of();
        private int cursor;
        private int last = -1;

        private String next(String[] phrases) {
            if (cursor >= order.size()) {
                List<Integer> shuffled = new ArrayList<>();
                for (int i = 0; i < phrases.length; i++) shuffled.add(i);
                Collections.shuffle(shuffled);
                if (shuffled.size() > 1 && shuffled.get(0) == last) {
                    Collections.swap(shuffled, 0, 1);
                }
                order = shuffled;
                cursor = 0;
            }
            int selected = order.get(cursor++);
            last = selected;
            return phrases[selected];
        }
    }

    private static final String[] FIRST_FINDS = {
        "О, смотри, что мне сегодня попалось в шахте: {item}!",
        "Есть! Я нашёл кое-что интересное: {item}!",
        "Так-так, а это у нас {item}. Хорошая находка!",
        "Смотри, что я откопал: {item}!",
        "Вот это удача! Моя находка — {item}!",
        "Я тут кое-что раздобыл: {item}!",
        "О, находка! Мне попался {item}!",
        "Не зря копал! Посмотри, что я нашёл: {item}!"
    };

    private static final String[] REPEAT_FINDS = {
        "Ничего себе, я уже {n}-й раз подряд нахожу {item}!",
        "Опять {item}! Это уже мой {n}-й подряд!",
        "Кажется, {item} меня преследует — уже {n}-й раз подряд!",
        "Снова {item}! Уже {n}-й раз подряд, представляешь?",
        "Угадай, что опять нашёл? {item}! Это уже {n}-й раз подряд!",
        "Да сколько же можно! Уже {n}-й раз подряд мне попадается {item}!",
        "Я уже привык видеть {item} — это ведь {n}-й раз подряд!",
        "Вот это серия! {item} попадается мне уже {n}-й раз подряд!"
    };

    private static final Map<StreakKey, Streak> STREAKS = new HashMap<>();
    private static final Map<BagKey, PhraseBag> PHRASE_BAGS = new HashMap<>();

    private MineFindsDialogue() {}

    private static boolean hasFindsSkill() {
        try {
            Class<?> openSkills = Class.forName(
                "net.donila.friend.skills.OpenSkills"
            );
            Method method = openSkills.getMethod(
                "\u043e\u0442\u043a\u0440\u044b\u0442",
                String.class,
                String.class
            );
            return Boolean.TRUE.equals(
                method.invoke(null, "mine", "\u043d\u0430\u0445\u043e\u0434\u043a\u0438")
            );
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    private static boolean isSpecialFind(ItemStack stack) {
        return stack.isOf(Items.ENCHANTED_BOOK)
            || stack.isOf(Items.GOLDEN_APPLE)
            || stack.getItem() instanceof MusicDiscItem;
    }

    public static void announce(Entity borya, ServerPlayerEntity player, ItemStack stack) {
        if (borya == null || player == null || stack == null || stack.isEmpty()) return;
        if (!hasFindsSkill() || !isSpecialFind(stack)) return;

        String itemId = Registries.ITEM.getId(stack.getItem()).toString();
        StreakKey streakKey = new StreakKey(borya.getUuid(), player.getUuid());
        Streak previous = STREAKS.get(streakKey);
        int count = previous != null && previous.itemId().equals(itemId)
            ? previous.count() + 1 : 1;

        STREAKS.put(streakKey, new Streak(itemId, count));

        boolean repeat = count > 1;
        String[] pool = repeat ? REPEAT_FINDS : FIRST_FINDS;
        BagKey key = new BagKey(borya.getUuid(), player.getUuid(), itemId, repeat);
        PhraseBag bag = PHRASE_BAGS.computeIfAbsent(key, ignored -> new PhraseBag());

        String itemName = stack.getName().getString();
        if (itemName == null || itemName.isBlank()) itemName = itemId;

        String line = bag.next(pool)
            .replace("{item}", itemName)
            .replace("{n}", Integer.toString(count));

        BoryaNether.sayMineFinds(borya, player, line);
    }

    public static void forgetPlayer(UUID player) {
        STREAKS.keySet().removeIf(key -> key.player().equals(player));
        PHRASE_BAGS.keySet().removeIf(key -> key.player().equals(player));
    }

    public static void clear() {
        STREAKS.clear();
        PHRASE_BAGS.clear();
    }
}
