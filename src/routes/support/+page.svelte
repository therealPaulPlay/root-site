<script>
	import GuideCard from "$lib/components/GuideCard.svelte";
	import * as Accordion from "$lib/components/ui/accordion/index.js";
	import Button from "$lib/components/ui/button/button.svelte";
	import { RiExternalLinkLine } from "svelte-remixicon";
	import { faq } from "$lib/state/faq.js";

	let { data } = $props();
</script>

<svelte:head>
	<title>Support</title>
	<!-- eslint-disable-next-line svelte/no-at-html-tags -->
	{@html data.structuredData}
</svelte:head>

<section class="relative flex h-80 w-full items-center justify-center overflow-hidden border-b lg:h-100 2xl:h-150">
	<img alt="support" src="/images/support/support-hero.jpg" class="h-full w-full object-cover" />
</section>

<section class="my-20 w-full space-y-4 border-y p-6 lg:p-8">
	<h2 class="text-3xl">FAQ</h2>
	<Accordion.Root type="single" class="w-full">
		{#each faq as { question, answer }, i}
			<Accordion.Item value="item-{i + 1}">
				<Accordion.Trigger>{question}</Accordion.Trigger>
				<Accordion.Content class="flex flex-col gap-4 text-balance">
					{#each answer as paragraph}
						<p>{paragraph}</p>
					{/each}
				</Accordion.Content>
			</Accordion.Item>
		{/each}
	</Accordion.Root>
</section>

<section class="mb-20 w-full space-y-4 border-y p-6 lg:p-8">
	<h2 class="text-3xl">Troubleshooting</h2>
	<Accordion.Root type="single" class="w-full">
		<Accordion.Item value="item-1">
			<Accordion.Trigger>The camera can't be reached</Accordion.Trigger>
			<Accordion.Content class="flex flex-col gap-4 text-balance">
				<p>
					Ensure the camera is connected to a stable WiFi. Moreover, your paired device needs to have a stable internet
					connection as well.
				</p>
				<p>
					If the product cannot be reached, try re-pairing your device by repeating the same setup process used during
					the initial setup. Re-pairing is safe and does not require removing the product beforehand.
				</p>
			</Accordion.Content>
		</Accordion.Item>
		<Accordion.Item value="item-2">
			<Accordion.Trigger>Encryption errors are showing up</Accordion.Trigger>
			<Accordion.Content class="flex flex-col gap-4 text-balance">
				<p>
					If errors such as "failed to decrypt..." appear, try re-pairing your device by repeating the same setup
					process used during the initial setup. Re-pairing is safe and does not require removing the product
					beforehand.
				</p>
				<p>During the pairing process, new keys will be securely exchanged.</p>
			</Accordion.Content>
		</Accordion.Item>
		<Accordion.Item value="item-3">
			<Accordion.Trigger>The camera does not boot up</Accordion.Trigger>
			<Accordion.Content class="flex flex-col gap-4 text-balance">
				<p>Rarely, SD cards can become corrupted or stop working.</p>
				<p>
					Try flashing the ROOT camera firmware onto a new SD card and inserting it into the product. A screwdriver may
					be needed to open up the upper part of the enclosure.
				</p>
			</Accordion.Content>
		</Accordion.Item>
		<Accordion.Item value="item-4">
			<Accordion.Trigger>The WiFi connection is unreliable</Accordion.Trigger>
			<Accordion.Content class="flex flex-col gap-4 text-balance">
				<p>
					Ensure your WiFi router provides a strong signal. Moreover, place the camera at least half a meter away from
					any solid metal objects.
				</p>
			</Accordion.Content>
		</Accordion.Item>
		<Accordion.Item value="item-5">
			<Accordion.Trigger>The camera makes a hissing noise</Accordion.Trigger>
			<Accordion.Content class="flex flex-col gap-4 text-balance">
				<p>
					A hiss or high-pitched tone (produced by the capacitors on the PCB) can be caused by a third-party charger.
					Some charging bricks, especially fast chargers rated for high wattages, don't deliver power cleanly at the low
					power the camera draws.
				</p>
			</Accordion.Content>
		</Accordion.Item>
	</Accordion.Root>
</section>

<section class="mb-20 w-full space-y-8 border-y p-6 lg:p-8">
	<h2 class="text-3xl">Guides</h2>
	<div class="flex w-full flex-wrap items-center gap-6">
		<GuideCard
			title="Building your own"
			subtitle="Learn how you can build your own Raspberry Pi security camera using the privacy-preserving ROOT software."
			href="/blog/building-your-own-security-camera"
		/>
	</div>
</section>

<section class="mb-20 w-full space-y-8 border-y p-6 lg:p-8">
	<h2 class="text-3xl">Community</h2>
	<Button variant="outline" href="https://www.reddit.com/r/ROOTPRIVACY" target="_blank"
		>Reddit <RiExternalLinkLine class="size-4" /></Button
	>
</section>
