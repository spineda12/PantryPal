import React, { useEffect, useMemo, useState } from "react";
import { View, Image, Text, StyleSheet } from "react-native";
import Ionicons from "@expo/vector-icons/Ionicons";

// TheMealDB names its ingredient pictures in the singular ("banana.png"), but
// people often type plurals ("Bananas"). For a TheMealDB link, also try the
// singular forms: bananas -> banana, tomatoes -> tomato, berries -> berry.
const MEALDB = /^(https:\/\/www\.themealdb\.com\/images\/ingredients\/)(.+)\.png$/i;

function candidateUris(uri) {
  if (!uri) return [];
  const match = uri.match(MEALDB);
  if (!match) return [uri];
  const [, base, name] = match;
  const names = [name];
  if (/ies$/i.test(name)) names.push(name.replace(/ies$/i, "y"));
  if (/es$/i.test(name)) names.push(name.replace(/es$/i, ""));
  if (/s$/i.test(name)) names.push(name.replace(/s$/i, ""));
  return [...new Set(names)].map((n) => `${base}${n}.png`);
}

// Shows an item's picture. If there's no picture or none of the links load,
// shows a basket icon instead. If a name is given, it's shown along the bottom.
export default function ItemImage({ uri, name, style }) {
  const candidates = useMemo(() => candidateUris(uri), [uri]);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => setAttempt(0), [uri]); // start over if the item changes

  const currentUri = candidates[attempt];

  return (
    <View style={[styles.container, style]}>
      {currentUri ? (
        <Image
          key={currentUri}
          source={{ uri: currentUri }}
          // TheMealDB pictures are cut-outs: show them whole with some room.
          // Other photos fill the card.
          style={MEALDB.test(currentUri) ? styles.cutout : styles.image}
          resizeMode={MEALDB.test(currentUri) ? "contain" : "cover"}
          onError={() => setAttempt((n) => n + 1)}
        />
      ) : (
        <View style={styles.placeholder}>
          <Ionicons name="basket-outline" size={48} color="#BCABAB" />
        </View>
      )}
      {name ? (
        <View style={styles.nameBar}>
          <Text style={styles.nameText} numberOfLines={1}>
            {name}
          </Text>
        </View>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { width: "100%", height: "100%", overflow: "hidden" },
  image: { width: "100%", height: "100%" },
  cutout: { width: "100%", height: "100%", transform: [{ scale: 0.8 }] },
  placeholder: { flex: 1, justifyContent: "center", alignItems: "center" },
  nameBar: {
    position: "absolute",
    bottom: 0,
    left: 0,
    right: 0,
    backgroundColor: "rgba(55, 48, 48, 0.8)",
    paddingVertical: 8,
    paddingHorizontal: 12,
  },
  nameText: { fontFamily: "Montaga", color: "#FFFFFF", fontSize: 16 },
});
