import AsyncStorage from "@react-native-async-storage/async-storage";
import { router } from "expo-router";

// The backend address. Set EXPO_PUBLIC_API_URL in a .env file (see .env.example).
// - Expo web / iOS simulator on the same computer: http://localhost:8080
// - Android emulator: http://10.0.2.2:8080
// - Real phone with Expo Go: http://YOUR-COMPUTER-IP:8080 (same Wi-Fi network)
export const API_URL = (process.env.EXPO_PUBLIC_API_URL || "http://localhost:8080").replace(/\/+$/, "");

// Google login goes through the backend's OAuth flow (web only for now).
// The backend needs GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET set (see the README).
export const GOOGLE_LOGIN_ENABLED = process.env.EXPO_PUBLIC_GOOGLE_LOGIN_ENABLED === "true";

// Saves what /api/auth/login (or Google login) sends back.
export const saveLogin = async ({ token, userId, username, name }) => {
  await AsyncStorage.setItem("token", String(token));
  await AsyncStorage.setItem("userId", String(userId));
  await AsyncStorage.setItem("username", String(username ?? ""));
  // The name shown in the app header. If the login didn't include one,
  // Home asks the backend for it (and shows the username meanwhile).
  if (name) {
    await AsyncStorage.setItem("name", String(name));
  } else {
    await AsyncStorage.removeItem("name");
  }
};

// Forgets the logged-in user on this device.
export const clearLogin = async () => {
  await AsyncStorage.multiRemove(["token", "userId", "username", "name"]);
};

// Use this instead of fetch() for every backend call except sign up and log in.
// It adds the login token; if the backend says the token is missing or expired
// (401), it logs out and goes to the login screen.
export const authFetch = async (url, options = {}) => {
  const token = await AsyncStorage.getItem("token");
  const response = await fetch(url, {
    ...options,
    headers: {
      ...(options.headers || {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
  });
  if (response.status === 401) {
    await clearLogin();
    router.replace("/logIn");
  }
  return response;
};
