<script>
	import * as Dialog from "$lib/components/ui/dialog";
	import { collectedLogs } from "$lib/state/logs.svelte";
	import { buttonVariants } from "./ui/button";
	import { RiAlertLine, RiSpam2Line, RiInformationLine, RiTerminalLine } from "svelte-remixicon";

	const icons = {
		log: RiTerminalLine,
		info: RiInformationLine,
		warn: RiAlertLine,
		error: RiSpam2Line
	};
</script>

<Dialog.Root>
	<Dialog.Trigger
		class={buttonVariants({
			variant: "outline"
		})}
	>
		View logs
	</Dialog.Trigger>
	<Dialog.Content>
		<Dialog.Header>
			<Dialog.Title>App logs</Dialog.Title>
		</Dialog.Header>
		<div class="relative h-60 overflow-hidden border bg-muted text-xs">
			<div
				class="of-top of-bottom of-length-2 h-full w-full space-y-2 overflow-x-hidden overflow-y-auto p-4 wrap-break-word"
			>
				{#if collectedLogs.length}
					{#each collectedLogs as log}
						{@const Icon = icons[log.level]}
						<p class="flex gap-2 select-text">
							<Icon class="mt-0.5 size-3 shrink-0 text-muted-foreground" />
							<span class="min-w-0">{log.message}</span>
						</p>
					{/each}
				{:else}
					<p>No logs collected in this session.</p>
				{/if}
			</div>
		</div>
	</Dialog.Content>
</Dialog.Root>
