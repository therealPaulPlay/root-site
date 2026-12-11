<script>
	import * as AlertDialog from "$lib/components/ui/alert-dialog";
	import * as Dialog from "$lib/components/ui/dialog";
	import Spinner from "$lib/components/ui/spinner/spinner.svelte";
	import { toast } from "svelte-sonner";

	let {
		relayCommInstance,
		productId,
		speedTestConfirmationOpen = $bindable(false),
		onRestartStream = () => {}
	} = $props();

	let isStarting = $state(false);
	let isTesting = $state(false);
	let connectionSpeed = $state(null);
	let speedTestResultOpen = $state(false);
	let resultTimeout;

	const bpsToMbps = (bps) => Math.round(100 * (bps / 1_000_000)) / 100;

	function handleResult(payload, error) {
		speedTestConfirmationOpen = false;
		onRestartStream(); // The product stopped the stream for the test, so restart it
		if (error || !payload.success) {
			toast.error("Failed to test connection speed: " + (error?.message || payload.error || "Unknown error"));
			return;
		}
		connectionSpeed = payload.connectionSpeed;
		speedTestResultOpen = true;
	}

	// The product pushes the result once the test is done since it takes a while
	async function startTest() {
		isStarting = true;
		try {
			const response = await relayCommInstance.request(productId, "testConnectionSpeed");
			if (!response.success) throw new Error(response.error || "Unknown error");
			if (!speedTestConfirmationOpen) return; // Closed in the meantime
			relayCommInstance.onPush(productId, "connectionSpeedResult", handleResult);
			resultTimeout = setTimeout(() => handleResult(null, new Error("Timed out")), 60_000);
			isTesting = true;
		} catch (error) {
			toast.error("Failed to test connection speed: " + error.message);
			speedTestConfirmationOpen = false;
		} finally {
			isStarting = false;
		}
	}

	$effect(() => {
		if (!speedTestConfirmationOpen) return;
		isTesting = false;
		return () => {
			relayCommInstance.offPush(productId, "connectionSpeedResult", handleResult);
			clearTimeout(resultTimeout);
		};
	});
</script>

<AlertDialog.Root bind:open={speedTestConfirmationOpen}>
	<AlertDialog.Content>
		<div class="relative">
			<AlertDialog.Header class={isTesting ? "invisible" : ""}>
				<AlertDialog.Title>Run speed test?</AlertDialog.Title>
				<AlertDialog.Description>
					This will start a connection speed test on the product and temporarily end its stream.
				</AlertDialog.Description>
			</AlertDialog.Header>
			{#if isTesting}
				<p class="absolute inset-0 flex items-center justify-center text-sm text-muted-foreground">
					Waiting for it to finish...
				</p>
			{/if}
		</div>
		<AlertDialog.Footer>
			<AlertDialog.Cancel disabled={isStarting || isTesting}>Cancel</AlertDialog.Cancel>
			<AlertDialog.Action disabled={isStarting || isTesting} onclick={startTest}>
				{#if isStarting}<Spinner />{/if}
				Start test
			</AlertDialog.Action>
		</AlertDialog.Footer>
	</AlertDialog.Content>
</AlertDialog.Root>

<Dialog.Root bind:open={speedTestResultOpen}>
	<Dialog.Content>
		<Dialog.Header>
			<Dialog.Title>Connection speed</Dialog.Title>
		</Dialog.Header>
		<div class="space-y-2 text-sm">
			<div class="flex justify-between">
				<span class="text-muted-foreground">Upload</span>
				<span>{bpsToMbps(connectionSpeed.uploadBps).toLocaleString()} Mbps</span>
			</div>
			<div class="flex justify-between">
				<span class="text-muted-foreground">Download</span>
				<span>{bpsToMbps(connectionSpeed.downloadBps).toLocaleString()} Mbps</span>
			</div>
			<div class="flex justify-between">
				<span class="text-muted-foreground">Access point</span>
				<span class="select-text">{connectionSpeed.accessPointBSSID || "N/A"}</span>
			</div>
		</div>
	</Dialog.Content>
</Dialog.Root>
