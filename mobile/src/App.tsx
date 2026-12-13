import React from 'react';
import { StatusBar } from 'react-native';
import { NavigationContainer } from '@react-navigation/native';
import { GestureHandlerRootView } from 'react-native-gesture-handler';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { AppNavigator } from './navigation/AppNavigator';
import { useOrderFlowStream } from './hooks/useOrderFlowStream';
import { THEME } from './constants/theme';

const BootstrapRoot: React.FC = () => {
  useOrderFlowStream();

  return (
    <NavigationContainer>
      <StatusBar barStyle="light-content" backgroundColor={THEME.bgPrimary} />
      <AppNavigator />
    </NavigationContainer>
  );
};

export default function App() {
  return (
    <GestureHandlerRootView style={{ flex: 1 }}>
      <SafeAreaProvider>
        <BootstrapRoot />
      </SafeAreaProvider>
    </GestureHandlerRootView>
  );
}
