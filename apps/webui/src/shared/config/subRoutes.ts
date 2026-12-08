import { TabName } from "./enums";

/** 二级页路由名（平铺，带 parentTab） */
export const SubRouteName = {
  ConfigSwitches: "config-switches",
  ConfigRuntime: "config-runtime",
  ConfigPower: "config-power",
  ConfigDaemon: "config-daemon",
  MoreDevice: "more-device",
  MoreTools: "more-tools",
  MoreAbout: "more-about",
} as const;

export type SubRouteName = (typeof SubRouteName)[keyof typeof SubRouteName];

export interface SubRouteMeta {
  parentTab: TabName;
  title: string;
}

export const SUB_ROUTE_META: Record<SubRouteName, SubRouteMeta> = {
  [SubRouteName.ConfigSwitches]: {
    parentTab: TabName.Config,
    title: "webui.routes.config_switches",
  },
  [SubRouteName.ConfigRuntime]: {
    parentTab: TabName.Config,
    title: "webui.routes.config_runtime",
  },
  [SubRouteName.ConfigPower]: {
    parentTab: TabName.Config,
    title: "webui.routes.config_power",
  },
  [SubRouteName.ConfigDaemon]: {
    parentTab: TabName.Config,
    title: "webui.routes.config_daemon",
  },
  [SubRouteName.MoreDevice]: {
    parentTab: TabName.More,
    title: "webui.routes.more_device",
  },
  [SubRouteName.MoreTools]: {
    parentTab: TabName.More,
    title: "webui.routes.more_tools",
  },
  [SubRouteName.MoreAbout]: {
    parentTab: TabName.More,
    title: "webui.routes.more_about",
  },
};

export function isSubRouteName(v: unknown): v is SubRouteName {
  return typeof v === "string" && v in SUB_ROUTE_META;
}

/** 当前路由所属底栏 Tab */
export function parentTabOfRoute(name: unknown, metaParent?: unknown): TabName {
  if (metaParent && Object.values(TabName).includes(metaParent as TabName)) {
    return metaParent as TabName;
  }
  if (isSubRouteName(name)) return SUB_ROUTE_META[name].parentTab;
  if (Object.values(TabName).includes(name as TabName)) return name as TabName;
  return TabName.Home;
}
