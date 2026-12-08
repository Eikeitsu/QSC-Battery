export const STRATEGY_ROW_IDS = {
  Power: "power",
  Temp: "temp",
  Full: "full",
  Compat: "compat",
  Current: "current",
} as const;

export type StrategyPlanKey =
  "powerPlan" | "tempPlan" | "fullPlan" | "compatPlan" | "currentPlan";

export interface StrategyRowDef {
  id: string;
  label: string;
  plan: StrategyPlanKey;
  requireCurrentFeature?: boolean;
}

export const STRATEGY_ROWS: readonly StrategyRowDef[] = [
  { id: STRATEGY_ROW_IDS.Power, label: "webui.strategy.power", plan: "powerPlan" },
  { id: STRATEGY_ROW_IDS.Temp, label: "webui.strategy.temp", plan: "tempPlan" },
  { id: STRATEGY_ROW_IDS.Full, label: "webui.strategy.full", plan: "fullPlan" },
  { id: STRATEGY_ROW_IDS.Compat, label: "webui.strategy.compat", plan: "compatPlan" },
  {
    id: STRATEGY_ROW_IDS.Current,
    label: "webui.strategy.current",
    plan: "currentPlan",
    requireCurrentFeature: true,
  },
];
