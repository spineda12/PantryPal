// The backend sends the browser here after a successful Google login, with a
// one-time code in the address (?code=...). We trade the code for a login token
// with a private POST request, so the token itself never appears in an address.
// (Only used when GOOGLE_LOGIN_ENABLED is turned on.)
import { useEffect, useRef } from "react";
import { View, ActivityIndicator } from "react-native";
import { useLocalSearchParams, useRouter } from "expo-router";
import { API_URL, saveLogin } from "../constants/api";

export default function OAuthCallback() {
  const { code } = useLocalSearchParams();
  const router = useRouter();
  // A code works only once, so never send it twice (e.g. if this page re-renders)
  const started = useRef(false);

  useEffect(() => {
    if (started.current) return;
    started.current = true;

    const finish = async () => {
      try {
        if (!code) throw new Error("No login code");
        const response = await fetch(`${API_URL}/api/auth/google/exchange`, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ code: String(code) }),
        });
        if (!response.ok) throw new Error(`Exchange failed: ${response.status}`);
        await saveLogin(await response.json());
        router.replace("/(tabs)");
      } catch (error) {
        console.error("Google login failed:", error);
        router.replace("/logIn?error=google");
      }
    };
    finish();
  }, [code]);

  return (
    <View style={{ flex: 1, justifyContent: "center", alignItems: "center", backgroundColor: "#524242" }}>
      <ActivityIndicator color="#ffffff" />
    </View>
  );
}
