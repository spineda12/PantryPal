import { API_URL, authFetch, clearLogin } from "../../constants/api";
import React, { useState, useEffect } from "react";
import AsyncStorage from "@react-native-async-storage/async-storage";
import {
  View,
  Text,
  StyleSheet,
  Dimensions,
  TextInput,
  ScrollView,
  TouchableOpacity,
  Modal,
  Alert,
  Platform,
} from "react-native";
import { useFonts } from "expo-font";
import { Link, useRouter } from "expo-router";
import Ionicons from "@expo/vector-icons/Ionicons";

import { usePantry } from "../../hooks/usePantry";
import ItemImage from "../../components/ItemImage";
import PopupCard, { popupImageStyle } from "../../components/PopupCard";
import EmptyState from "../../components/EmptyState";

const { width } = Dimensions.get("window");
const isMobile = width < 600;

const categories = [
  "fruit",
  "vegetable",
  "meat",
  "seafood",
  "dairy",
  "grain",
  "condiment",
  "other", // anything else you keep in the pantry: paper towels, straws, foil...
];

const Index = () => {
  const [selectedCategory, setSelectedCategory] = useState(null);
  const [pantryItems, setPantryItems] = useState([]);
  const [filteredItems, setFilteredItems] = useState([]);
  const [searchQuery, setSearchQuery] = useState("");
  const [isUserModalVisible, setIsUserModalVisible] = useState(false);
  const [isAddModalVisible, setIsAddModalVisible] = useState(false);
  const [selectedItem, setSelectedItem] = useState(null);
  const [isItemModalVisible, setIsItemModalVisible] = useState(false);
  const [isAddingItem, setIsAddingItem] = useState(false);
  // Shown inside the add form (e.g. no category picked) so the form stays open
  const [addFormError, setAddFormError] = useState(null);

  const [newItemData, setNewItemData] = useState({
    item_name: "",
    item_category: "",
    item_url: "",
    item_quantity: "",
    isFavorite: false,
  });
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [username, setUsername] = useState("");

  const router = useRouter();
  const { fetchItems, addItem, toggleFavorite } = usePantry();

  const [fontsLoaded] = useFonts({
    Montaga: require("../../assets/fonts/Montaga-Regular.ttf"),
  });

  useEffect(() => {
    const checkAuthAndLoadItems = async () => {
      try {
        const userId = await AsyncStorage.getItem("userId");
        if (!userId) {
          router.push("/login");
          return;
        }
        // Show the person's name (saved at login). Logins from before names
        // were saved only have the username, so ask the backend once.
        const savedName = await AsyncStorage.getItem("name");
        if (savedName) {
          setUsername(savedName);
        } else {
          setUsername((await AsyncStorage.getItem("username")) || "");
          authFetch(`${API_URL}/api/auth/me`)
            .then((res) => (res.ok ? res.json() : null))
            .then(async (me) => {
              const name = me?.name || me?.username;
              if (name) {
                await AsyncStorage.setItem("name", name);
                setUsername(name);
              }
            })
            .catch(() => {}); // keep showing the username
        }
        loadItems();
      } catch (error) {
        console.error("Error checking auth:", error);
        router.push("/login");
      }
    };

    checkAuthAndLoadItems();
  }, []);
  // New effect to handle both search and category filtering
  useEffect(() => {
    let result = pantryItems;

    // Apply category filter if selected
    if (selectedCategory) {
      result = result.filter((item) => item.itemCategory === selectedCategory);
    }

    // Apply search filter if there's a search query
    if (searchQuery.trim()) {
      const query = searchQuery.toLowerCase().trim();
      result = result.filter(
        (item) =>
          item.itemName.toLowerCase().includes(query) ||
          item.itemCategory.toLowerCase().includes(query)
      );
    }

    setFilteredItems(result);
  }, [searchQuery, selectedCategory, pantryItems]);

  const loadItems = async () => {
    const fetchItemDetails = async (items) => {  

      const updatedItems = await Promise.all(
        items.map(async (item) => {
          try {
              const response = await authFetch(
                `${API_URL}/items/${item.itemId}`
              );
              const itemDetails = await response.json();
              // Merge the item info with this user's data for it
              // (quantity + favorite live on the userItem, not the item).
              return {
                ...itemDetails,
                userItemId: item.id,
                quantity: item.quantity,
                isFavorite: Boolean(item.isFavorite),
              };
          } catch (error) {
            console.error("Error fetching item details:", error);
            return null;
          }
        })
      );
      const validItems = updatedItems.filter(Boolean);
      setPantryItems(validItems);
      setFilteredItems(validItems);
    };
    try {
      setIsLoading(true);
      const items = await fetchItems();
      await fetchItemDetails(items);
        
   
    } catch (error) {
      console.error("Error loading items:", error);
      setError("Failed to load items: " + error.message);
    } finally {
      setIsLoading(false);
    }
  };

  const handleLogout = async () => {
    try {
      await clearLogin(); // forget the token, user id and username
      setIsUserModalVisible(false);
      router.push("/login");
    } catch (error) {
      console.error("Error during logout:", error);
    }
  };

  const handleFavoriteToggle = async (itemId) => {
    try {
      const currentItem = pantryItems.find((item) => item.id === itemId);
      if (!currentItem) return;

      const currentStatus = Boolean(currentItem.isFavorite);
      const newFavoriteStatus = !currentStatus;

      const updatedItems = pantryItems.map((item) =>
        item.id === itemId ? { ...item, isFavorite: newFavoriteStatus } : item
      );

      setPantryItems(updatedItems);
      setFilteredItems(
        selectedCategory
          ? updatedItems.filter(
              (item) => item.itemCategory === selectedCategory
            )
          : updatedItems
      );

      // Update modal if open
      if (selectedItem?.id === itemId) {
        setSelectedItem((prev) => ({
          ...prev,
          isFavorite: newFavoriteStatus,
        }));
      }

      // Call API with boolean value
      await toggleFavorite(itemId, newFavoriteStatus);
    } catch (error) {
      console.error("Error toggling favorite:", error);
      loadItems();
    }
  };
  // Changes an item's quantity by +1 or -1 from the popup and saves it
  const changeQuantity = async (item, change) => {
    const newQuantity = Math.max(0, (item.quantity || 0) + change);
    if (newQuantity === item.quantity) return; // already at 0
    try {
      const response = await authFetch(`${API_URL}/userItems/${item.userItemId}`, {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ quantity: newQuantity }),
      });
      if (!response.ok) {
        throw new Error(`HTTP error! status: ${response.status}`);
      }
      const updated = await response.json();
      const applyQuantity = (i) =>
        i.userItemId === item.userItemId ? { ...i, quantity: updated.quantity } : i;
      setPantryItems((prev) => prev.map(applyQuantity));
      setFilteredItems((prev) => prev.map(applyQuantity));
      setSelectedItem((prev) => (prev ? applyQuantity(prev) : prev));
    } catch (error) {
      console.error("Error changing quantity:", error);
      alert("Failed to update quantity. Please try again.");
    }
  };

  // Asks "are you sure?" (browser dialog on web, native alert on phones)
  const confirmAction = (title, message) =>
    new Promise((resolve) => {
      if (Platform.OS === "web") {
        resolve(window.confirm(`${title}\n\n${message}`));
        return;
      }
      Alert.alert(title, message, [
        { text: "Cancel", style: "cancel", onPress: () => resolve(false) },
        { text: "Remove", style: "destructive", onPress: () => resolve(true) },
      ]);
    });

  const handleDeleteItem = async (item) => {
    const confirmed = await confirmAction(
      "Remove item?",
      `Remove ${item.itemName} from your pantry?`
    );
    if (!confirmed) return;

    try {
      const response = await authFetch(`${API_URL}/userItems/${item.userItemId}`, {
        method: "DELETE",
      });
      if (!response.ok) {
        throw new Error(`HTTP error! status: ${response.status}`);
      }
      setPantryItems((prev) => prev.filter((i) => i.userItemId !== item.userItemId));
      setFilteredItems((prev) => prev.filter((i) => i.userItemId !== item.userItemId));
      setIsItemModalVisible(false);
      setSelectedItem(null);
    } catch (error) {
      console.error("Error deleting item:", error);
      setError("Failed to remove item. Please try again.");
    }
  };

  const handleAddItem = async (e) => {
    if (e) e.preventDefault();
    if (isAddingItem) return;

    // Validate fields first
    if (!newItemData.item_name.trim() || !newItemData.item_category) {
      setAddFormError("Please enter a name and pick a category");
      return;
    }
    // The image link is optional, but if one is typed it must be a web address
    // (otherwise, e.g. a quantity typed in the wrong box would break the picture)
    const imageUrl = newItemData.item_url.trim();
    if (imageUrl && !/^https?:\/\/\S+$/i.test(imageUrl)) {
      setAddFormError("Picture link must start with http:// or https:// (or leave it empty)");
      return;
    }
    setAddFormError(null);

    setIsAddingItem(true);
    try {
      const userId = await AsyncStorage.getItem("userId");
      if (!userId) {
        router.push("/login");
        return;
      }

      const newItem = await addItem({
        itemName: newItemData.item_name,
        itemCategory: newItemData.item_category,
        // No image URL? Use TheMealDB's free ingredient picture for this name.
        itemUrl:
          newItemData.item_url.trim() ||
          `https://www.themealdb.com/images/ingredients/${encodeURIComponent(
            newItemData.item_name.trim().toLowerCase().replace(/\s+/g, "_")
          )}.png`,
        quantity: parseInt(newItemData.item_quantity, 10) || 1,
      });

      if (newItem) {
        setNewItemData({
          item_name: "",
          item_category: "",
          item_url: "",
          item_quantity: "",
          isFavorite: false,
        });
        setError(null);
        setIsAddModalVisible(false);
        await loadItems(); // Refresh the items list
      }
    } catch (error) {
      console.error("Error adding item:", error);
      setError("Failed to add item. Please try again.");
    } finally {
      setIsAddingItem(false);
    }
  };

  const handleCategoryFilter = (category) => {
    setSelectedCategory(category === selectedCategory ? null : category);
  };

  const handleSearch = (text) => {
    setSearchQuery(text);
  };

  if (!fontsLoaded) return null;

  if (isLoading) {
    return (
      <View style={[styles.container, styles.centerContent]}>
        <Text style={styles.loadingText}>Loading pantry items...</Text>
      </View>
    );
  }

  if (error) {
    return (
      <View style={[styles.container, styles.centerContent]}>
        <Text style={styles.errorText}>{error}</Text>
      </View>
    );
  }

  // One item card (picture, name and favorite heart)
  const renderCard = (item) => (
    <TouchableOpacity
      key={item.id}
      style={styles.imageBackground}
      onPress={() => {
        setSelectedItem(item);
        setIsItemModalVisible(true);
      }}
    >
      <ItemImage uri={item.itemUrl} name={item.itemName} />
      <TouchableOpacity
        style={[
          styles.favoriteIconContainer,
          item.isFavorite && styles.favoriteIconContainerActive,
        ]}
        onPress={(e) => {
          e.stopPropagation();
          handleFavoriteToggle(item.id);
        }}
      >
        <Ionicons
          name={item.isFavorite ? "heart" : "heart-outline"}
          size={24}
          color={item.isFavorite ? "#ff6b6b" : "#685858"}
        />
      </TouchableOpacity>
    </TouchableOpacity>
  );

  // All items in two rows that scroll sideways (same layout as Restock and Favorites)
  const renderGrid = () => {
    const half = Math.ceil(filteredItems.length / 2);
    return (
      <View style={styles.gridContainer}>
        <View style={styles.gridRow}>{filteredItems.slice(0, half).map(renderCard)}</View>
        <View style={styles.gridRow}>{filteredItems.slice(half).map(renderCard)}</View>
      </View>
    );
  };

  return (
    <View style={styles.container}>
      <View style={styles.content}>
        <View style={styles.headerSection}>
          <View style={styles.headerRow}>
            <Text style={styles.title}>PantryPal</Text>
            <View style={styles.navigation}>
              <Text style={styles.navText}>pantry</Text>
              <Link href="/recipe" style={styles.navText}>
                <Text style={styles.navText}>recipes</Text>
              </Link>
              <Link href="/restock" style={styles.navText}>
                <Text style={styles.navText}>restock</Text>
              </Link>
              <Link href="/favorites" style={styles.navText}>
                <Text style={styles.navText}>favorites</Text>
              </Link>
            </View>
          </View>

          <View style={styles.titleRow}>
            {/* One line only: long names shrink a little (phones) and end in "…",
                so the + and account buttons always stay on screen */}
            <Text
              style={styles.username}
              numberOfLines={1}
              adjustsFontSizeToFit
              minimumFontScale={0.6}
            >
              {username || "My Pantry"}
            </Text>
            <View style={styles.userControls}>
              <TouchableOpacity
                style={styles.addButton}
                onPress={() => setIsAddModalVisible(true)}
                accessibilityRole="button"
                accessibilityLabel="Add item"
              >
                <Ionicons
                  name="add"
                  size={isMobile ? 32 : 40}
                  color="#BCABAB"
                />
              </TouchableOpacity>
              <TouchableOpacity
                onPress={() => setIsUserModalVisible(true)}
                style={styles.userButton}
                accessibilityRole="button"
                accessibilityLabel="Account menu"
              >
                <Ionicons
                  name="person-circle-outline"
                  size={isMobile ? 32 : 40}
                  color="#BCABAB"
                />
              </TouchableOpacity>
            </View>
          </View>

          <View style={styles.searchSection}>
            <Ionicons
              style={styles.searchIcon}
              name="search"
              size={24}
              color="#BCABAB"
            />
            <TextInput
              style={styles.input}
              placeholder="Search pantry..."
              placeholderTextColor="#BCABAB"
              value={searchQuery}
              onChangeText={handleSearch}
            />
            {searchQuery.length > 0 && (
              <TouchableOpacity
                style={styles.clearButton}
                onPress={() => setSearchQuery("")}
              >
                <Ionicons name="close-circle" size={20} color="#BCABAB" />
              </TouchableOpacity>
            )}
          </View>
        </View>

        <View style={styles.mainContentContainer}>
          <View style={styles.categoriesContainer}>
            {categories.map((category) => (
              <TouchableOpacity
                key={category}
                style={[
                  styles.categoryButton,
                  selectedCategory === category && styles.selectedCategory,
                ]}
                onPress={() => handleCategoryFilter(category)}
              >
                <Text style={styles.categoryText}>{category}</Text>
              </TouchableOpacity>
            ))}
          </View>

          {filteredItems.length > 0 ? (
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={true}
              contentContainerStyle={styles.scrollContainer}
            >
              {renderGrid()}
            </ScrollView>
          ) : pantryItems.length === 0 ? (
            <EmptyState
              title="Your pantry is empty"
              message="Tap + to add your first item."
            />
          ) : (
            <EmptyState
              icon="search-outline"
              title="No items match"
              message="Try a different search or category."
            />
          )}
        </View>

        {/* Item Detail popup */}
        <PopupCard
          visible={isItemModalVisible}
          onClose={() => setIsItemModalVisible(false)}
        >
          {selectedItem && (
            <>
              <ItemImage uri={selectedItem.itemUrl} style={popupImageStyle} />
              <Text style={styles.modalItemTitle}>
                {selectedItem.itemName}
              </Text>
              <Text style={styles.modalItemCategory}>
                Category: {selectedItem.itemCategory}
              </Text>
              <View
                style={{
                  flexDirection: "row",
                  alignItems: "center",
                  justifyContent: "center",
                  marginTop: 10,
                }}
              >
                <TouchableOpacity
                  style={{ padding: 8 }}
                  onPress={() => changeQuantity(selectedItem, -1)}
                >
                  <Ionicons name="remove-circle-outline" size={28} color="#BCABAB" />
                </TouchableOpacity>
                <Text style={[styles.modalItemCategory, { marginHorizontal: 12 }]}>
                  Quantity: {selectedItem.quantity ?? 0}
                </Text>
                <TouchableOpacity
                  style={{ padding: 8 }}
                  onPress={() => changeQuantity(selectedItem, 1)}
                >
                  <Ionicons name="add-circle-outline" size={28} color="#BCABAB" />
                </TouchableOpacity>
              </View>
              <TouchableOpacity
                style={[
                  styles.favoriteButton,
                  selectedItem.isFavorite && styles.favoriteButtonActive,
                ]}
                onPress={() => handleFavoriteToggle(selectedItem.id)}
              >
                <Ionicons
                  name={selectedItem.isFavorite ? "heart" : "heart-outline"}
                  size={24}
                  color={selectedItem.isFavorite ? "#ff6b6b" : "#685858"}
                />
                <Text
                  style={[
                    styles.favoriteButtonText,
                    selectedItem.isFavorite &&
                      styles.favoriteButtonTextActive,
                  ]}
                >
                  {selectedItem.isFavorite
                    ? "Favorited"
                    : "Add to Favorites"}
                </Text>
              </TouchableOpacity>
              <TouchableOpacity
                style={styles.deleteButton}
                onPress={() => handleDeleteItem(selectedItem)}
              >
                <Ionicons name="trash-outline" size={22} color="#E0A3A3" />
                <Text style={styles.deleteButtonText}>Remove from pantry</Text>
              </TouchableOpacity>
            </>
          )}
        </PopupCard>

        {/* Add Item popup */}
        <PopupCard
          visible={isAddModalVisible}
          onClose={() => {
            setIsAddModalVisible(false);
            setAddFormError(null);
          }}
          title="Add item"
          maxWidth={380}
        >
          <Text style={styles.categoryPickerLabel}>Name</Text>
          <TextInput
            style={styles.modalInput}
            placeholder="e.g. apples, rice, paper towels"
            placeholderTextColor="#9A8A8A"
            value={newItemData.item_name}
            onChangeText={(text) =>
              setNewItemData({ ...newItemData, item_name: text })
            }
          />
          {/* Category picker: same list as the sidebar buttons */}
          <Text style={styles.categoryPickerLabel}>Category</Text>
          <View style={styles.categoryPicker}>
            {categories.map((category) => {
              const isSelected = newItemData.item_category === category;
              return (
                <TouchableOpacity
                  key={category}
                  style={[
                    styles.categoryOption,
                    isSelected && styles.categoryOptionSelected,
                  ]}
                  onPress={() => {
                    setNewItemData({ ...newItemData, item_category: category });
                    setAddFormError(null);
                  }}
                >
                  <Text
                    style={[
                      styles.categoryOptionText,
                      isSelected && styles.categoryOptionTextSelected,
                    ]}
                  >
                    {category}
                  </Text>
                </TouchableOpacity>
              );
            })}
          </View>
          {addFormError ? (
            <Text style={styles.addFormErrorText}>{addFormError}</Text>
          ) : null}
          <Text style={styles.categoryPickerLabel}>Quantity</Text>
          <TextInput
            style={styles.modalInput}
            placeholder="1"
            placeholderTextColor="#9A8A8A"
            keyboardType="number-pad"
            value={newItemData.item_quantity}
            onChangeText={(text) =>
              setNewItemData({
                ...newItemData,
                item_quantity: text.replace(/[^0-9]/g, ""),
              })
            }
          />
          <Text style={styles.categoryPickerLabel}>Picture link (optional)</Text>
          <TextInput
            style={styles.modalInput}
            placeholder="Leave empty for an automatic picture"
            placeholderTextColor="#9A8A8A"
            keyboardType="url"
            autoCapitalize="none"
            autoCorrect={false}
            value={newItemData.item_url}
            onChangeText={(text) =>
              setNewItemData({ ...newItemData, item_url: text })
            }
          />
          <TouchableOpacity
            style={styles.addItemButton}
            onPress={handleAddItem}
          >
            <Text style={styles.addItemButtonText}>Add Item</Text>
          </TouchableOpacity>
        </PopupCard>

        {/* User Modal */}
        <Modal
          animationType="fade"
          transparent={true}
          visible={isUserModalVisible}
          onRequestClose={() => setIsUserModalVisible(false)}
        >
          <TouchableOpacity
            style={styles.modalOverlay}
            activeOpacity={1}
            onPress={() => setIsUserModalVisible(false)}
          >
            <View style={styles.userModalContent}>
              <TouchableOpacity
                style={styles.userModalItem}
                onPress={handleLogout}
              >
                <Ionicons name="log-out-outline" size={24} color="#BCABAB" />
                <Text style={styles.userModalText}>Log Out</Text>
              </TouchableOpacity>
            </View>
          </TouchableOpacity>
        </Modal>
      </View>
    </View>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: "#524242",
  },
  favoriteButton: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    padding: 10,
    marginTop: 15,
    backgroundColor: "#524242",
    borderRadius: 8,
    borderWidth: 1,
    borderColor: "#685858",
  },
  favoriteButtonActive: {
    backgroundColor: "#ffffff15",
    borderColor: "#ff6b6b",
  },
  favoriteButtonText: {
    color: "#BCABAB",
    fontFamily: "Montaga",
    fontSize: 16,
    marginLeft: 8,
  },
  favoriteButtonTextActive: {
    color: "#ff6b6b",
  },
  favoriteIconContainer: {
    position: "absolute",
    top: 10,
    right: 10,
    backgroundColor: "rgba(255, 255, 255, 0.3)",
    borderRadius: 20,
    padding: 8,
    zIndex: 1,
  },
  favoriteIconContainerActive: {
    backgroundColor: "rgba(255, 255, 255, 0.5)",
  },
  centerContent: {
    justifyContent: "center",
    alignItems: "center",
  },
  content: {
    flex: 1,
    width: "100%",
    paddingLeft: 20,
  },
  headerSection: {
    paddingRight: 20,
  },
  headerRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    marginTop: isMobile ? 32 : 40,
    alignItems: "center",
    paddingRight: 20,
  },
  navigation: {
    flexDirection: "row",
    marginEnd: 50,
    display: isMobile ? "none" : "flex",
  },
  titleRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    marginTop: 20,
  },
  mainContentContainer: {
    flex: 1,
    flexDirection: "row",
    marginTop: 20,
  },
  categoriesContainer: {
    width: 100,
    backgroundColor: "#373030",
    borderRadius: 15,
    paddingVertical: 20,
    marginRight: 20,
    alignSelf: "flex-start",
  },
  categoryButton: {
    paddingVertical: 15,
    paddingHorizontal: 10,
  },
  selectedCategory: {
    backgroundColor: "#524242",
  },
  scrollContainer: {
    paddingRight: 40,
  },
  gridContainer: {
    flex: 1,
    paddingRight: 20,
  },
  gridRow: {
    flexDirection: "row",
    marginBottom: 20,
  },
  title: {
    fontFamily: "Montaga",
    fontSize: isMobile ? 36 : 46,
    color: "#BCABAB",
  },
  navText: {
    fontFamily: "Montaga",
    fontSize: isMobile ? 22 : 26,
    color: "#BCABAB",
    margin: 20,
  },
  username: {
    flex: 1, // take the space the buttons don't need...
    flexShrink: 1, // ...and give way to them instead of pushing them off screen
    marginRight: 12,
    fontFamily: "Montaga",
    fontSize: isMobile ? 42 : 56,
    color: "#ffffff",
  },
  searchSection: {
    flexDirection: "row",
    backgroundColor: "#373030",
    borderRadius: 30,
    marginVertical: 20,
    alignItems: "center",
    paddingHorizontal: 12,
  },
  searchIcon: {
    padding: 12,
  },
  input: {
    flex: 1,
    padding: 12,
    color: "#BCABAB",
    fontSize: 16,
    fontFamily: "Montaga",
  },
  imageBackground: {
    width: 200,
    height: 300,
    backgroundColor: "#685858",
    borderRadius: 25,
    marginRight: 20,
    overflow: "hidden",
    position: "relative",
  },
  categoryText: {
    fontFamily: "Montaga",
    fontSize: 16,
    color: "#BCABAB",
    textAlign: "center",
  },
  userControls: {
    flexDirection: "row",
    alignItems: "center",
    gap: 15,
    flexShrink: 0, // the + and account buttons never get squeezed
  },
  modalOverlay: {
    flex: 1,
    backgroundColor: "rgba(0, 0, 0, 0.5)",
    justifyContent: "center",
    alignItems: "center",
  },
  loadingText: {
    color: "#BCABAB",
    fontSize: 18,
    textAlign: "center",
    fontFamily: "Montaga",
  },
  errorText: {
    color: "#ff6b6b",
    fontSize: 18,
    textAlign: "center",
    fontFamily: "Montaga",
  },
  modalInput: {
    backgroundColor: "#ffffff",
    padding: 12,
    borderRadius: 8,
    marginBottom: 10,
    width: "100%",
    fontFamily: "Montaga",
  },
  categoryPickerLabel: {
    color: "#BCABAB",
    fontFamily: "Montaga",
    fontSize: 16,
    marginBottom: 6,
  },
  categoryPicker: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 6,
    marginBottom: 10,
  },
  categoryOption: {
    paddingVertical: 6,
    paddingHorizontal: 10,
    borderRadius: 15,
    borderWidth: 1,
    borderColor: "#685858",
  },
  categoryOptionSelected: {
    backgroundColor: "#BCABAB",
    borderColor: "#BCABAB",
  },
  categoryOptionText: {
    color: "#BCABAB",
    fontFamily: "Montaga",
    fontSize: 14,
  },
  categoryOptionTextSelected: {
    color: "#373030",
  },
  addFormErrorText: {
    color: "#ff6b6b",
    fontFamily: "Montaga",
    fontSize: 14,
    marginBottom: 10,
  },
  userModalContent: {
    position: "absolute",
    top: 100,
    right: 20,
    backgroundColor: "#373030",
    borderRadius: 15,
    padding: 10,
    minWidth: 150,
  },
  userModalItem: {
    flexDirection: "row",
    alignItems: "center",
    padding: 10,
    gap: 10,
  },
  addItemButton: {
    backgroundColor: "#524242",
    padding: 12,
    borderRadius: 8,
    alignItems: "center",
  },
  addItemButtonText: {
    color: "#BCABAB",
    fontFamily: "Montaga",
    fontSize: 16,
  },
  modalItemTitle: {
    color: "#FFFFFF",
    fontFamily: "Montaga",
    fontSize: 24,
    textAlign: "center",
    marginBottom: 10,
  },
  modalItemCategory: {
    color: "#BCABAB",
    fontFamily: "Montaga",
    fontSize: 18,
    textAlign: "center",
  },
  userModalText: {
    fontFamily: "Montaga",
    color: "#BCABAB",
    fontSize: 16,
  },
  userButton: {
    padding: 5,
  },
  addButton: {
    padding: 5,
  },
  clearButton: {
    padding: 8,
  },
  deleteButton: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    padding: 10,
    marginTop: 10,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: "#E0A3A3",
  },
  deleteButtonText: {
    color: "#E0A3A3",
    fontFamily: "Montaga",
    fontSize: 16,
    marginLeft: 8,
  },
});

export default Index