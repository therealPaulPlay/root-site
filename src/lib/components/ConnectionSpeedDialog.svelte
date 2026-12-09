<script>
	import * as Dialog from "$lib/components/ui/dialog";
	import { toast } from "svelte-sonner";

	let { relayCommInstance, productId, open = $bindable(false) } = $props();

	let connectionSpeed = $state(null);

	const bpsToMbps = (bps) => Math.round(100 * (bps / 1_000_000)) / 100;

	async function loadConnectionSpeed() {
		connectionSpeed = null;
		try {
			const response = await relayCommInstance.request(productId, "getConnectionSpeed");
			if (!response.success) throw new Error(response.error || "Unknown error");
			connectionSpeed = response.connectionSpeed;
		} catch (error) {
			toast.error("Failed to load connection speed: " + error.message);
			open = false;
		}
	}

	$effect(() => {
		if (open) loadConnectionSpeed();
	});
</script>

<Dialog.Root bind:open>
	<Dialog.Content>
		<Dialog.Header>
			<Dialog.Title>Connection speed</Dialog.Title>
		</Dialog.Header>
		{const tested = $derived(Boolean(connectionSpeed?.measuredAt))}
		<div class="space-y-2 text-sm">
			<div class="flex justify-between">
				<span class="text-muted-foreground">Upload</span>
				<span>
					{connectionSpeed ? (tested ? bpsToMbps(connectionSpeed.uploadBps).toLocaleString() : "N/A") : "..."} Mbps
				</span>
			</div>
			<div class="flex justify-between">
				<span class="text-muted-foreground">Download</span>
				<span>
					{connectionSpeed ? (tested ? bpsToMbps(connectionSpeed.downloadBps).toLocaleString() : "N/A") : "..."} Mbps
				</span>
			</div>
			<div class="flex justify-between">
				<span class="text-muted-foreground">Tested at</span>
				<span>
					{connectionSpeed
						? tested
							? new Date(connectionSpeed.measuredAt).toLocaleString(undefined, {
									dateStyle: "short",
									timeStyle: "short"
								})
							: "N/A"
						: "..."}
				</span>
			</div>
			<div class="flex justify-between">
				<span class="text-muted-foreground">Access point</span>
				<span class="select-text">{connectionSpeed ? connectionSpeed.accessPointBSSID || "N/A" : "..."}</span>
			</div>
		</div>
	</Dialog.Content>
</Dialog.Root>
