package com.coint.economy.risk;

import com.coint.economy.economy.PriceRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Heuristic wash-trade detector for the terminal.
 *
 * <p>It never blocks or delays a deal: a successful buy/sell is recorded, matched against the
 * recent window and, when the score is high enough, an audit embed is sent to Discord.</p>
 *
 * <p>The checks are relative (round trips, repeated pairs, price deviation), so they keep working
 * after the price list grows from LV to LuV/ZPM tiers.</p>
 */
public final class WashTradeDetector {
    private static final long WINDOW_MS = 30L * 60L * 1000L;
    private static final long FREQUENT_MS = 10L * 60L * 1000L;
    private static final int MAX_DEALS = 2_000;
    private static final int ALERT_SCORE = 40;

    private record Deal(long at, UUID actor, String actorName, UUID counterparty,
                        String counterpartyName, ItemStack item, int quantity,
                        long totalPrice, boolean buy) {
        long unitPrice() {
            return quantity <= 0 ? 0L : Math.max(0L, totalPrice / quantity);
        }
    }

    private static final Deque<Deal> DEALS = new ArrayDeque<>();

    private WashTradeDetector() {
    }

    public static void recordBuy(ServerPlayer buyer, UUID sellerId, String sellerName,
                                 ItemStack item, int quantity, long totalPrice) {
        record(buyer, sellerId, sellerName, item, quantity, totalPrice, true);
    }

    public static void recordSell(ServerPlayer seller, UUID buyerId, String buyerName,
                                  ItemStack item, int quantity, long totalPrice) {
        record(seller, buyerId, buyerName, item, quantity, totalPrice, false);
    }

    private static void record(ServerPlayer actor, UUID counterparty, String counterpartyName,
                               ItemStack stack, int quantity, long totalPrice, boolean buy) {
        if (actor == null || stack == null || stack.isEmpty() || quantity <= 0) return;
        try {
            long now = System.currentTimeMillis();
            Deal current = new Deal(now, actor.getUUID(), actor.getGameProfile().getName(),
                    counterparty, counterpartyName, stack.copyWithCount(1), quantity,
                    totalPrice, buy);

            List<String> reasons = new ArrayList<>();
            int score = 0;
            int sameItem = 0;
            int sameActor = 0;
            long marketUnit = marketUnit(stack);

            synchronized (DEALS) {
                for (Deal previous : DEALS) {
                    if (now - previous.at > WINDOW_MS) break;
                    if (!ItemStack.matches(previous.item, current.item)) continue;

                    if (previous.actor.equals(current.actor) && previous.buy != current.buy) {
                        if (score < 40) {
                            score += 40;
                            reasons.add("круговой buy→sell одного предмета (+40)");
                        }
                        long delta = current.unitPrice() - previous.unitPrice();
                        if (previous.unitPrice() > 0
                                && Math.abs(delta) * 100L / previous.unitPrice() >= 20L) {
                            score += 15;
                            reasons.add("цена изменилась более чем на 20% (+15)");
                        }
                    }

                    if (previous.actor.equals(current.counterparty)
                            && previous.counterparty.equals(current.actor)
                            && previous.buy != current.buy) {
                        score += 35;
                        reasons.add("встречная сделка той же пары (+35)");
                    }

                    if (now - previous.at <= FREQUENT_MS) {
                        if (previous.actor.equals(current.actor)) {
                            sameActor++;
                            if (ItemStack.matches(previous.item, current.item)
                                    && previous.quantity == current.quantity
                                    && previous.totalPrice == current.totalPrice) {
                                sameItem++;
                            }
                        }
                    }
                }

                if (sameActor >= 5) {
                    score += 15;
                    reasons.add("слишком много сделок за 10 минут (+15)");
                }
                if (sameItem >= 2) {
                    score += 15;
                    reasons.add("повтор одинаковой сделки (+15)");
                }

                DEALS.addFirst(current);
                while (DEALS.size() > MAX_DEALS) DEALS.removeLast();
            }

            if (marketUnit > 0L && current.unitPrice() > 0L) {
                long ratio = current.unitPrice() * 100L / marketUnit;
                if (ratio >= 300L || ratio <= 50L) {
                    score += 20;
                    reasons.add("цена далека от рыночной (" + ratio + "%) (+20)");
                }
            }
            if (totalPrice >= 10_000L) {
                score += 5;
                reasons.add("крупная сумма (+5)");
            }

            if (score >= ALERT_SCORE) {
                String itemId = String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
                String itemName = com.coint.economy.trade.ItemNames.display(stack);
                StringBuilder text = new StringBuilder();
                text.append("**").append(actor.getGameProfile().getName()).append("**")
                        .append(buy ? " купил" : " продал").append("\n")
                        .append("Контрагент: **").append(counterpartyName == null
                                ? "?" : counterpartyName).append("**\n")
                        .append("Товар: ").append(quantity).append(" × **").append(itemName)
                        .append("** (`").append(itemId).append("`)\n")
                        .append("Цена: ").append(format(unitPrice(current))).append(" G/шт · ")
                        .append(format(totalPrice)).append(" G всего");
                if (marketUnit > 0L) {
                    text.append("\nРыночная: ").append(format(marketUnit)).append(" G/шт");
                }
                text.append("\nСигналы: ").append(String.join("; ", reasons));
                com.coint.ui.discord.DiscordLog.risk(
                        "Подозрительная сделка · " + Math.min(100, score), text.toString());
            }
        } catch (Throwable ignored) {
            // An audit helper must never break a successful trade.
        }
    }

    private static long marketUnit(ItemStack stack) {
        try {
            String id = String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
            return PriceRegistry.priceOf(id);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static long unitPrice(Deal deal) {
        return deal.quantity() <= 0 ? 0L : deal.totalPrice() / deal.quantity();
    }

    private static String format(long units) {
        return String.format(java.util.Locale.ROOT, "%,d", units).replace(',', ' ');
    }
}
