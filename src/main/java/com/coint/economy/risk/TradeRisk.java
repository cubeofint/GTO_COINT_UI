package com.coint.economy.risk;

import com.coint.economy.economy.GluonMath;
import com.coint.economy.economy.PriceRegistry;
import com.coint.economy.pricecalc.PriceCalcStorage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Lightweight risk score for a completed player-to-player trade.
 *
 * <p>Only annotates the existing trade log: it never cancels or delays the exchange.</p>
 */
public final class TradeRisk {
    private static final long PAIR_WINDOW_MS = 30L * 60L * 1000L;
    private static final int MAX_PAIRS = 500;

    public record Report(int score, List<String> reasons, int unpriced) {
        public boolean risky() {
            return score > 0;
        }
    }

    private record PairDeal(long at, UUID a, UUID b) {
    }

    private static final Deque<PairDeal> PAIRS = new ArrayDeque<>();

    private TradeRisk() {
    }

    public static Report evaluate(ServerPlayer a, ServerPlayer b,
                                  ItemStack[] forA, ItemStack[] forB,
                                  long aCoins, long bCoins) {
        List<String> reasons = new ArrayList<>();
        int score = 0;
        int unknown = 0;
        try {
            long itemsForA = value(forA);
            long itemsForB = value(forB);
            long valueForA = itemsForA + bCoins;
            long valueForB = itemsForB + aCoins;
            int unknownA = unknown(forA);
            int unknownB = unknown(forB);
            unknown = unknownA + unknownB;
            long max = Math.max(valueForA, valueForB);
            long min = Math.max(1L, Math.min(valueForA, valueForB));

            if (unknown > 3) {
                score += 10;
                reasons.add("много предметов без цены (+10)");
            }

            if (max >= 10_000_000L) {
                score += 5;
                reasons.add("крупная сделка (+5)");
            }

            boolean emptyA = isEmpty(forA) && bCoins == 0L;
            boolean emptyB = isEmpty(forB) && aCoins == 0L;
            if (emptyA || emptyB) {
                // One side gives nothing at all: suspicious at any meaningful value, not only
                // when the other side pays coins.
                if (max >= 50_000L) {
                    score += 40;
                    reasons.add("одна сторона пустая (+40)");
                } else if (max >= 5_000L) {
                    score += 25;
                    reasons.add("одна сторона пустая (+25)");
                }
            }

            // Relative imbalance tiers: catch moderate overpay/underpay, not only extreme cases.
            if (valueForA > 0L && valueForB > 0L) {
                long ratio = max / min;
                if (ratio >= 20L && max >= 50_000L) {
                    score += 40;
                    reasons.add("перекос стоимости " + ratio + "× (+40)");
                } else if (ratio >= 8L && max >= 100_000L) {
                    score += 30;
                    reasons.add("перекос стоимости " + ratio + "× (+30)");
                } else if (ratio >= 4L && max >= 300_000L) {
                    score += 20;
                    reasons.add("перекос стоимости " + ratio + "× (+20)");
                }
            }

            // Items with no price cannot be valued: a large coin payment for them is still worth a look.
            if (itemsForB == 0L && unknownB > 0 && aCoins >= 500_000L && isEmpty(forA)) {
                score += 25;
                reasons.add("предметы без цены за " + (aCoins / 1000L) + " G (+25)");
            }
            if (itemsForA == 0L && unknownA > 0 && bCoins >= 500_000L && isEmpty(forB)) {
                score += 25;
                reasons.add("предметы без цены за " + (bCoins / 1000L) + " G (+25)");
            }

            if (a.getStats().getValue(net.minecraft.stats.Stats.CUSTOM
                    .get(net.minecraft.stats.Stats.PLAY_TIME)) < 60L * 60L * 20L
                    && max >= 5_000_000L) {
                score += 25;
                reasons.add("новый аккаунт получает крупную сумму (+25)");
            }

            long now = System.currentTimeMillis();
            int samePair = 0;
            synchronized (PAIRS) {
                for (PairDeal deal : PAIRS) {
                    if (now - deal.at > PAIR_WINDOW_MS) break;
                    if ((deal.a.equals(a.getUUID()) && deal.b.equals(b.getUUID()))
                            || (deal.a.equals(b.getUUID()) && deal.b.equals(a.getUUID()))) {
                        samePair++;
                    }
                }
                PAIRS.addFirst(new PairDeal(now, a.getUUID(), b.getUUID()));
                while (PAIRS.size() > MAX_PAIRS) PAIRS.removeLast();
            }
            if (samePair >= 3) {
                score += 15;
                reasons.add("частые сделки этой пары (+15)");
            }
        } catch (Throwable ignored) {
            // Risk scoring must never break the trade itself.
        }
        return new Report(Math.min(100, score), reasons, unknown);
    }

    private static long value(ItemStack[] stacks) {
        long total = 0L;
        if (stacks == null) return 0L;
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) continue;
            String id = String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
            long price = unitPrice(id);
            if (price > 0L) total += price * stack.getCount();
        }
        return total;
    }

    private static int unknown(ItemStack[] stacks) {
        int unknown = 0;
        if (stacks == null) return 0;
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) continue;
            String id = String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
            if (unitPrice(id) <= 0L) unknown++;
        }
        return unknown;
    }

    /**
     * Highest known unit value: the economy registry first, then the public "minimum" price.
     * Flat test mode prices every base item at 1 G, so the curated minimum must be able to win.
     */
    private static long unitPrice(String itemId) {
        long price = PriceRegistry.priceOf(itemId);
        try {
            ResourceLocation id = ResourceLocation.tryParse(itemId);
            if (id != null) {
                Double base = PriceCalcStorage.getItemUnitPrice(id);
                if (base != null && Double.isFinite(base) && base > 0D) {
                    price = Math.max(price, GluonMath.fromDisplay(base));
                }
            }
        } catch (Throwable ignored) {
            // Valuation is best effort; the trade itself must never be affected.
        }
        return price;
    }

    private static boolean isEmpty(ItemStack[] stacks) {
        if (stacks == null) return true;
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty()) return false;
        }
        return true;
    }
}
