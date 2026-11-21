"""Offline estimates only. Run with Python 3; no Minecraft server or third-party packages."""
import csv, math
from pathlib import Path

def armor_damage(damage, armor=20, toughness=12, protection=20):
    armor_points = min(20, max(armor / 5, armor - damage / (2 + toughness / 4)))
    return damage * (1 - armor_points / 25) * (1 - min(20, max(0, protection)) / 25)

def arrow_outcomes(power, speed=3, base=2, critical=True, multiplier=1):
    impact = math.ceil(speed * (base + (0.5 * power + 0.5 if power else 0)))
    return [(impact + extra) * multiplier for extra in range(impact // 2 + 2 if critical else 1)]

def mean(values):
    return sum(values) / len(values)

def main():
    # Fixed impact speed 3.0, all burst arrows hit; these are deliberately upper-bound volley cases.
    # Separate base-shot and extra-volley rates. New auto III does not trigger all burst extras at 5/s.
    cases = [
        ("Both Bow Power V", arrow_outcomes(5), 1, 0, 1, 0),
        ("Both Bow Power X", arrow_outcomes(10), 1, 0, 1, 0),
        ("Old Bow Power X + Burst III", arrow_outcomes(10), 1, 1, 1, 3),
        ("New PvE Bow Power X + Burst III", arrow_outcomes(10), 1, .35, 1, 3),
        ("New PvP Bow Power X + Burst III", arrow_outcomes(10), 1, .30, 1, 3),
        ("New PvP Bow Power X + Homing + Burst III", arrow_outcomes(10, multiplier=.75), 1, .30, 1, 3),
        ("Old Crossbow + Burst III + Auto III", arrow_outcomes(0, speed=3.15, critical=False), 1, 1, 2, 6),
        ("New PvE Crossbow + Burst III + Auto III (rate upper bound)", arrow_outcomes(0, speed=3.15, critical=False), 1, .35, 5, 6),
        ("New PvP Crossbow + Burst III + Auto III (rate upper bound)", arrow_outcomes(0, speed=3.15, critical=False), 1, .30, 5, 6),
        ("Old Crossbow + Multishot + Burst III + Auto III (all lanes)", arrow_outcomes(0, speed=3.15, critical=False), 3, 1, 2, 6),
        ("New PvP Crossbow + Multishot + Burst III + Auto III (all lanes, upper bound)", arrow_outcomes(0, speed=3.15, critical=False), 3, .30, 5, 6),
        ("Old Deflection counter", arrow_outcomes(0, base=8), 1, 0, 0, 0),
        ("New Deflection III counter", [min(x,6) for x in arrow_outcomes(0, base=2,critical=False)], 1, 0, 0, 0),
    ]
    out = Path(__file__).with_name("combat-estimates.csv")
    with out.open("w", encoding="utf-8-sig", newline="") as f:
        writer = csv.writer(f)
        writer.writerow(["case", "raw_base_min_HP", "raw_base_max_HP", "raw_base_mean_HP", "lanes", "extra_damage_multiplier", "base_volleys_per_second", "extra_volleys_per_second", "protection_IV_all_hits_upper_DPS_HP", "protection_cap_all_hits_upper_DPS_HP", "protection_cap_single_base_hit_HP"])
        for name, outcomes, lanes, multiplier, base_rate, extra_rate in cases:
            def dps(protection):
                return lanes*(base_rate*mean([armor_damage(x,protection=protection) for x in outcomes])
                    +extra_rate*mean([armor_damage(x*multiplier,protection=protection) for x in outcomes]))
            writer.writerow([name,min(outcomes),max(outcomes),round(mean(outcomes),5),lanes,multiplier,base_rate,extra_rate,
                             round(dps(16),5),round(dps(20),5),round(mean([armor_damage(x) for x in outcomes]),5)])
    print(out.name)
    print("Power V / X additive base damage:", 3, 5.5)
    print("Quick Charge III / IV / V charge ticks:", [math.floor((1.25 - .25 * x) * 20) for x in [3, 4, 5]])
    print("Unbreaking III / X expected tool durability multiplier:", 4, 11)
    print("Unbreaking III / X expected armor durability multiplier:", [round(1 / (1 - .4 * x / (x + 1)), 5) for x in [3, 10]])
    print("Fortune III / V simple ore expected yield:", [sum([1, *range(1, x + 2)]) / (x + 2) for x in [3, 5]])
    print("Model assumes no shield, potions, cooldown interference, absorption, healing, distance loss or missed shots. 1 HP = half a heart.")

if __name__ == "__main__":
    main()
