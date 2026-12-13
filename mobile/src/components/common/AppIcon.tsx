import React from 'react';
import Ionicons from 'react-native-vector-icons/Ionicons';
import MaterialCommunityIcons from 'react-native-vector-icons/MaterialCommunityIcons';
import { TRADING_ICON_MAP, TradingIconName } from '../../assets/icons/iconMap';
import { THEME } from '../../constants/theme';

interface AppIconProps {
  name: TradingIconName;
  size?: number;
  color?: string;
}

export const AppIcon: React.FC<AppIconProps> = ({
  name,
  size = 20,
  color = THEME.textPrimary,
}) => {
  const mapping = TRADING_ICON_MAP[name];

  if (mapping.family === 'Ionicons') {
    return <Ionicons name={mapping.name} size={size} color={color} />;
  }
  return <MaterialCommunityIcons name={mapping.name} size={size} color={color} />;
};
