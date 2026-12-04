import React from 'react';
import type { Store } from '../store';
import { ChatView } from '../ChatView';
import { ToolsPage, MiniAppsPage, McpPage, UsagePage, DataPage, SettingsPage } from '../Pages';
import { PluginManagerPage } from '../PluginPage';
import { KernelPage } from '../KernelPage';
import { TaskPage } from '../TaskPage';
import { ui } from './uikit';
import {
  IcChat, IcGrid, IcTools, IcPlug, IcChart, IcSpark, IcSettings, IcWand, IcLayers, IcClock
} from '../icons';

export interface PluginCtx {
  store: Store;
  setPage: (id: string) => void;
}

export interface PocketPlugin {
  id: string;
  name: string;
  /** emoji 或自定义图标节点 */
  icon: React.ReactNode;
  order: number;
  /** 是否出现在侧栏导航 */
  nav: boolean;
  /** 用户不可关闭（如对话页） */
  locked?: boolean;
  /** 外部插件标记 */
  external?: boolean;
  /** 一段简短描述，插件管理页展示 */
  description?: string;
  Component: React.ComponentType<PluginCtx>;
}

const wrap = (Comp: React.ComponentType<{ store: Store }>) =>
  function Page({ store }: PluginCtx) {
    return <Comp store={store} />;
  };

export const builtinPlugins: PocketPlugin[] = [
  {
    id: 'chat', name: '对话', icon: <IcChat size={17} />, order: 10, nav: true, locked: true,
    description: '核心对话页：Agent 循环、工具调用、卡片渲染',
    Component: ({ store, setPage }) => <ChatView store={store} setPage={setPage} />
  },
  {
    id: 'miniapps', name: '小程序', icon: <IcGrid size={17} />, order: 20, nav: true,
    description: 'AI 生成的小应用，本地沙箱运行',
    Component: wrap(MiniAppsPage)
  },
  {
    id: 'tools', name: '工具', icon: <IcTools size={17} />, order: 30, nav: true,
    description: '查看并开关 AI 可调用的全部工具',
    Component: wrap(ToolsPage)
  },
  {
    id: 'mcp', name: 'MCP', icon: <IcPlug size={17} />, order: 40, nav: true,
    description: '接入远端 MCP 服务器的工具',
    Component: wrap(McpPage)
  },
  {
    id: 'usage', name: '用量', icon: <IcChart size={17} />, order: 50, nav: true,
    description: 'Token 消耗统计',
    Component: wrap(UsagePage)
  },
  {
    id: 'tasks', name: '任务', icon: <IcClock size={17} />, order: 55, nav: true,
    description: '后台运行、排队与工具调用记录',
    Component: wrap(TaskPage)
  },
  {
    id: 'data', name: '本地数据', icon: <IcSpark size={17} />, order: 60, nav: true,
    description: '备忘录、账本、提醒',
    Component: wrap(DataPage)
  },
  {
    id: 'settings', name: '设置', icon: <IcSettings size={17} />, order: 70, nav: true,
    description: '模型、主题与运行方式',
    Component: wrap(SettingsPage)
  },
  {
    id: 'plugins', name: '插件', icon: <IcWand size={17} />, order: 80, nav: true,
    description: '管理可插拔的界面插件',
    Component: wrap(PluginManagerPage)
  },
  {
    id: 'kernel', name: '内核', icon: <IcLayers size={17} />, order: 85, nav: true,
    description: '插件依赖图、服务注册表与装配日志',
    Component: wrap(KernelPage)
  }
];

export { ui };
