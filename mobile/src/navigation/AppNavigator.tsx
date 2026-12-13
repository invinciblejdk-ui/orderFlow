import React from 'react';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { AppIcon } from '../components/common/AppIcon';
import { ConnectionBadge } from '../components/common/ConnectionBadge';
import { THEME } from '../constants/theme';
import { useTradingStore } from '../store/useTradingStore';
import { WatchlistScreen } from '../screens/WatchlistScreen';
import { OrderFlowChartScreen } from '../screens/OrderFlowChartScreen';
import { InstitutionalFlowScreen } from '../screens/InstitutionalFlowScreen';
import { DomAndProfileScreen } from '../screens/DomAndProfileScreen';
import { AlertsAndTapeScreen } from '../screens/AlertsAndTapeScreen';
import { SettingsScreen } from '../screens/SettingsScreen';

const Tab = createBottomTabNavigator();

export const AppNavigator: React.FC = () => {
  const connected = useTradingStore((s) => s.connected);
  const feedMode = useTradingStore((s) => s.feedMode);
  const alertCount = useTradingStore((s) => s.alerts.length);

  return (
    <Tab.Navigator
      screenOptions={{
        headerStyle: { backgroundColor: THEME.bgPrimary },
        headerTintColor: THEME.textPrimary,
        headerRight: () => <ConnectionBadge connected={connected} mode={feedMode} />,
        headerRightContainerStyle: { paddingRight: 12 },
        tabBarStyle: {
          backgroundColor: THEME.bgCard,
          borderTopColor: THEME.border,
          height: 60,
          paddingBottom: 6,
        },
        tabBarActiveTintColor: THEME.goldWhaleLine,
        tabBarInactiveTintColor: THEME.textMuted,
      }}
    >
      <Tab.Screen
        name="Watchlist"
        component={WatchlistScreen}
        options={{
          title: 'Markets (7)',
          tabBarIcon: ({ color, size }) => <AppIcon name="watchlist" size={size} color={color} />,
        }}
      />
      <Tab.Screen
        name="OrderFlow"
        component={OrderFlowChartScreen}
        options={{
          title: 'Heatmap',
          tabBarIcon: ({ color, size }) => <AppIcon name="heatmapChart" size={size} color={color} />,
        }}
      />
      <Tab.Screen
        name="Flow"
        component={InstitutionalFlowScreen}
        options={{
          title: 'Whale Flow',
          tabBarIcon: ({ color, size }) => (
            <AppIcon name="institutionalFlow" size={size} color={color} />
          ),
        }}
      />
      <Tab.Screen
        name="DOM"
        component={DomAndProfileScreen}
        options={{
          title: 'DOM 20L',
          tabBarIcon: ({ color, size }) => <AppIcon name="domLadder" size={size} color={color} />,
        }}
      />
      <Tab.Screen
        name="Alerts"
        component={AlertsAndTapeScreen}
        options={{
          title: 'Alerts',
          tabBarBadge: alertCount > 0 ? alertCount : undefined,
          tabBarIcon: ({ color, size }) => <AppIcon name="alerts" size={size} color={color} />,
        }}
      />
      <Tab.Screen
        name="Settings"
        component={SettingsScreen}
        options={{
          title: 'Config',
          tabBarIcon: ({ color, size }) => <AppIcon name="settings" size={size} color={color} />,
        }}
      />
    </Tab.Navigator>
  );
};
