import { Capacitor, registerPlugin } from "@capacitor/core";
import { deriveSessionP256 } from "root-e2ee-protocol";
import { AtHomeDetection } from "./atHomeDetection.js";

const STORAGE_KEY = "pairedProducts";

// Native storage plugin for syncing product keys to iOS/Android native layer
// so notification service extensions can access them for decryption
const NativeStorage = Capacitor.isNativePlatform() ? registerPlugin("NativeStorage") : null;

function syncToNative(products) {
	// Only sync the fields needed for notification decryption
	const minimal = products.map((p) => ({
		id: p.id,
		productPublicKey: p.productPublicKey,
		devicePrivateKey: p.devicePrivateKey,
		previousDevicePrivateKey: p.previousDevicePrivateKey,
		sharedKeyType: p.sharedKeyType
	}));
	NativeStorage?.sync({ products: JSON.stringify(minimal) }).catch((error) =>
		console.error("Failed to sync products to native storage:", error)
	);
}

export function getAllProducts() {
	const data = localStorage.getItem(STORAGE_KEY);
	try {
		return data ? JSON.parse(data) : [];
	} catch (error) {
		console.error("Error getting all products:", error);
		return [];
	}
}

export function getProduct(productId) {
	return getAllProducts().find((p) => p.id === productId) || null;
}

export function saveProduct(product) {
	if (
		!product.id ||
		!product.name ||
		!product.productPublicKey ||
		!product.devicePublicKey ||
		!product.devicePrivateKey ||
		product.previousDevicePrivateKey === undefined || // Can explicitly be null
		!product.sharedKeyType ||
		!product.deviceKeyCreatedAt ||
		!product.model
	) {
		throw new Error(
			"Product must have id, name, productPublicKey, devicePublicKey, devicePrivateKey, previousDevicePrivateKey, sharedKeyType, deviceKeyCreatedAt, and model"
		);
	}

	const products = getAllProducts();
	const index = products.findIndex((p) => p.id === product.id);

	if (index >= 0) products[index] = product;
	else products.push(product);

	try {
		localStorage.setItem(STORAGE_KEY, JSON.stringify(products));
		syncToNative(products);
	} catch (error) {
		console.error("Failed to save product:", error);
	}
}

export function moveProduct(productId, isUp) {
	const products = getAllProducts();
	const index = products.findIndex((p) => p.id === productId);
	const targetIndex = index + (isUp ? -1 : 1);
	if (index < 0 || targetIndex < 0 || targetIndex >= products.length) return;

	[products[index], products[targetIndex]] = [products[targetIndex], products[index]];

	try {
		localStorage.setItem(STORAGE_KEY, JSON.stringify(products));
		syncToNative(products);
	} catch (error) {
		console.error("Failed to move product:", error);
	}
}

export function removeProduct(productId) {
	AtHomeDetection?.disable({ productId });
	const products = getAllProducts().filter((p) => p.id !== productId);
	try {
		localStorage.setItem(STORAGE_KEY, JSON.stringify(products));
		syncToNative(products);
	} catch (error) {
		console.error("Failed to remove product:", error);
	}
}

// Keys on disk are base64-encoded; the library works in raw Uint8Array at the boundary
export function b64ToBytes(s) {
	const binary = atob(s);
	return Uint8Array.from(binary, (ch) => ch.charCodeAt(0));
}

export function bytesToB64(bytes) {
	let binary = "";
	for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
	return btoa(binary);
}

// Derive an AES-GCM session from P-256 keys for talking to a paired product (e.g. over Bluetooth)
export async function sessionFromProductP256(productId) {
	const p = getProduct(productId);
	if (!p) throw new Error(`Product ${productId} not paired`);
	return deriveSessionP256(b64ToBytes(p.devicePrivateKey), b64ToBytes(p.productPublicKey));
}

// KeyStore adapter for root-e2ee-protocol
export const pairedProductsKeyStore = {
	async getServerPublicKey(productId) {
		const p = getProduct(productId);
		if (!p?.productPublicKey) return null;
		return { key: b64ToBytes(p.productPublicKey), keyType: p.sharedKeyType };
	},
	async getCurrentPrivateKey(productId) {
		const p = getProduct(productId);
		if (!p?.devicePrivateKey) return null;
		return {
			key: b64ToBytes(p.devicePrivateKey),
			keyType: p.sharedKeyType,
			createdAt: p.deviceKeyCreatedAt
		};
	},
	async getPreviousPrivateKey(productId) {
		const p = getProduct(productId);
		if (!p?.previousDevicePrivateKey) return null;
		return {
			key: b64ToBytes(p.previousDevicePrivateKey),
			keyType: p.sharedKeyType
		};
	},
	async commitNewPrivateKey(productId, newPrivateKey) {
		const p = getProduct(productId);
		if (!p) throw new Error(`Product ${productId} not found`);
		p.previousDevicePrivateKey = p.devicePrivateKey;
		p.devicePrivateKey = bytesToB64(newPrivateKey.key);
		p.sharedKeyType = newPrivateKey.keyType;
		p.deviceKeyCreatedAt = Date.now();
		saveProduct(p);
	},
	async revertToPreviousPrivateKey(productId) {
		const p = getProduct(productId);
		if (!p?.previousDevicePrivateKey) return;
		p.devicePrivateKey = p.previousDevicePrivateKey;
		p.previousDevicePrivateKey = null;
		p.deviceKeyCreatedAt = Date.now();
		saveProduct(p);
	}
};
