export type Role = 'user' | 'assistant';

export interface ToolCallRecord {
  id: string;
  name: string;
  arguments: string;
  result?: string;
  ok?: boolean;
}

export interface Message {
  id: number;
  conversationId: number;
  role: Role;
  content: string;
  reasoning?: string;
  cards?: CardPayload[];
  toolCalls?: ToolCallRecord[];
  steps?: any[];
  isError?: boolean;
  createdAt: number;
}

export interface Conversation {
  id: number;
  title: string;
  createdAt: number;
  updatedAt: number;
  pinned?: boolean;
  archived?: boolean;
  roleId?: number;
}

export interface ApiProfile {
  id: number;
  name: string;
  baseUrl: string;
  apiKey: string;
  model: string;
  temperature: number;
  maxTokens: number;
  supportsToolCalling: boolean;
  isDefault?: boolean;
}

export interface CardPayload {
  type: string;
  title?: string;
  subtitle?: string;
  emoji?: string;
  accent?: string;
  markdown?: string;
  url?: string;
  html?: string;
  items?: any[];
  stats?: any[];
  table?: { columns: string[]; rows: string[][] } | null;
  links?: any[];
  images?: string[];
  confirmLabel?: string;
  actionPrompt?: string;
  miniApp?: { appId: number; name: string; emoji: string; view: any };
  ui?: any;
  standalone?: boolean;
}

export interface Settings {
  themeMode: 'light' | 'dark';
  activeProfileId: number;
  activeConversationId: number;
  expertMode: boolean;
  expertMaxSteps: number;
  speedMode: 'TURBO' | 'FAST' | 'EXPERT';
  planMode: 'AUTO' | 'ALWAYS' | 'OFF';
  enableUtilityTools: boolean;
  enableDesktopTools: boolean;
  enableCustomTools: boolean;
  enableMcpTools: boolean;
  sidebarCollapsed: boolean;
  enabledPlugins?: Record<string, boolean>;
}

export interface Snapshot {
  conversations: Conversation[];
  messages: Message[];
  profiles: ApiProfile[];
  tools: any[];
  mcpServers: any[];
  miniApps: any[];
  notes: any[];
  ledger: any[];
  reminders: any[];
  goals: any[];
  skills: any[];
  personas: any[];
  usage: any[];
  settings: Settings;
}

export interface AgentEvent {
  type: string;
  conversationId: number;
  [k: string]: any;
}
