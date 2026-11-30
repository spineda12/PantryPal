import React from "react";
import { View, Text, StyleSheet } from "react-native";
import Ionicons from "@expo/vector-icons/Ionicons";

// Friendly message for a list with nothing to show, e.g. an empty pantry
// or a search with no results. Same look on every screen.
export default function EmptyState({ icon = "basket-outline", title, message }) {
  return (
    <View style={styles.container}>
      <Ionicons name={icon} size={44} color="#BCABAB" />
      <Text style={styles.title}>{title}</Text>
      {message ? <Text style={styles.message}>{message}</Text> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
    paddingVertical: 48,
    paddingHorizontal: 24,
    minHeight: 220,
  },
  title: {
    fontFamily: "Montaga",
    fontSize: 22,
    color: "#FFFFFF",
    marginTop: 14,
    textAlign: "center",
  },
  message: {
    fontFamily: "Montaga",
    fontSize: 16,
    color: "#BCABAB",
    marginTop: 8,
    textAlign: "center",
    maxWidth: 320,
    lineHeight: 22,
  },
});
