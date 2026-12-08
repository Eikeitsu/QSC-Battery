import { computed } from "vue";
import { STRATEGY_ROWS, type StrategyPlanKey } from "@/shared/config/strategy";
import { useI18n } from "@/shared/i18n";
import { useAppStore } from "@/stores";

export function useStrategyRows() {
  const store = useAppStore();
  const { t } = useI18n();
  return computed(() => {
    const plans: Record<StrategyPlanKey, string> = {
      powerPlan: store.powerPlan,
      tempPlan: store.tempPlan,
      fullPlan: store.fullPlan,
      compatPlan: store.compatPlan,
      currentPlan: store.currentPlan,
    };
    return STRATEGY_ROWS.filter(
      (row) => !row.requireCurrentFeature || store.currentFeature,
    ).map((row) => ({
      id: row.id,
      label: t(row.label),
      value: plans[row.plan],
    }));
  });
}
