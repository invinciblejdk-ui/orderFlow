export type TradingIconName =
  | 'watchlist'
  | 'heatmapChart'
  | 'institutionalFlow'
  | 'domLadder'
  | 'alerts'
  | 'settings'
  | 'whale'
  | 'velocityBlast'
  | 'bullArrow'
  | 'bearArrow'
  | 'spotLeadLag'
  | 'liquidityWall'
  | 'iceberg'
  | 'connected'
  | 'disconnected';

export interface IconMapping {
  family: 'MaterialCommunityIcons' | 'Ionicons';
  name: string;
}

export const TRADING_ICON_MAP: Record<TradingIconName, IconMapping> = {
  watchlist: { family: 'MaterialCommunityIcons', name: 'view-grid-outline' },
  heatmapChart: { family: 'MaterialCommunityIcons', name: 'chart-timeline-variant' },
  institutionalFlow: { family: 'MaterialCommunityIcons', name: 'chart-areaspline' },
  domLadder: { family: 'MaterialCommunityIcons', name: 'format-list-numbered' },
  alerts: { family: 'Ionicons', name: 'notifications-outline' },
  settings: { family: 'Ionicons', name: 'settings-outline' },
  whale: { family: 'MaterialCommunityIcons', name: 'crown-outline' },
  velocityBlast: { family: 'MaterialCommunityIcons', name: 'lightning-bolt' },
  bullArrow: { family: 'MaterialCommunityIcons', name: 'arrow-up-bold' },
  bearArrow: { family: 'MaterialCommunityIcons', name: 'arrow-down-bold' },
  spotLeadLag: { family: 'MaterialCommunityIcons', name: 'pulse' },
  liquidityWall: { family: 'MaterialCommunityIcons', name: 'wall' },
  iceberg: { family: 'MaterialCommunityIcons', name: 'snowflake' },
  connected: { family: 'MaterialCommunityIcons', name: 'wifi' },
  disconnected: { family: 'MaterialCommunityIcons', name: 'wifi-off' },
};
