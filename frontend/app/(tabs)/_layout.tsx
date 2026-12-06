import * as React from 'react';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Dimensions } from "react-native";
import { Tabs } from 'expo-router';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

const { width } = Dimensions.get('window');
const isMobile = width < 600;

const tabs = () => {
  // Space taken by the phone's status bar / notch (0 in a browser)
  const insets = useSafeAreaInsets();
  return (
      <Tabs
        screenOptions={{
            // Start every screen below the status bar, on the app's brown
            sceneStyle: { paddingTop: insets.top, backgroundColor: '#524242' },
            tabBarActiveTintColor: '#ffffff',
            tabBarStyle: {
                backgroundColor: '#373030',
                borderTopWidth: 0,
                height: 60,
                display: isMobile? 'flex' : 'none',
                },
            tabBarShowLabel: false,
            headerShown: false,
      }}
      >
        <Tabs.Screen name="index" options={{title: 'Home',  tabBarIcon: ({ color, focused }) => (
            <Ionicons name={focused ? 'home-sharp' : 'home-outline'} color={color as string} size={24} />
          ),}} />   
        <Tabs.Screen name="recipe" options={{tabBarIcon:({color})=> (
          <Ionicons name="list" size={24} color={color as string} />
        ),}} /> 
        <Tabs.Screen name="restock" options={{tabBarIcon:({color})=> (
          <Ionicons name="time" size={24} color={color as string} />
        ),}} /> 
        <Tabs.Screen name="favorites" options={{tabBarIcon:({color})=> (
          <Ionicons name="heart" size={24} color={color as string} />
        ),}} /> 
      </Tabs>
  );
}

export default tabs;