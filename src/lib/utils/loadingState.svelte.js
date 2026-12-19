import { SvelteMap } from "svelte/reactivity";

export class LoadingState {
	#map = new SvelteMap();
	#waitUntilDone = [];

	// Track loading state with counter to make sure concurrent loads all need to finish
	set(key, isLoading) {
		const count = this.#map.get(key) ?? 0;
		if (isLoading) this.#map.set(key, count + 1);
		else {
			// Only if all loads for this key are done, remove it
			if (count <= 1) {
				this.#map.delete(key);
				this.#updateWaiting(key);
			} else this.#map.set(key, count - 1);
		}
	}

	is(key) {
		return this.#map.has(key);
	}

	any(...keys) {
		return keys.some((k) => this.#map.has(k));
	}

	none(...keys) {
		return keys.every((k) => !this.#map.has(k));
	}

	// Wait until all keys have finished loading
	promise(...keys) {
		if (this.none(...keys)) return Promise.resolve();
		return new Promise((resolve) => {
			this.#waitUntilDone.push({ keys, resolve });
		});
	}

	#updateWaiting(changedKey) {
		this.#waitUntilDone = this.#waitUntilDone.filter(({ keys, resolve }) => {
			if (!keys.includes(changedKey)) return true;
			if (keys.every((k) => !this.#map.has(k))) {
				resolve();
				return false;
			}
			return true;
		});
	}
}
