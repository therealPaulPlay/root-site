import { faq } from "$lib/state/faq.js";

export function load() {
	const structuredData = {
		"@context": "https://schema.org",
		"@type": "FAQPage",
		mainEntity: faq.map(({ question, answer }) => ({
			"@type": "Question",
			name: question,
			acceptedAnswer: { "@type": "Answer", text: answer.join("\n\n") }
		}))
	};

	return {
		structuredData: `<script type="application/ld+json">${JSON.stringify(structuredData)}</script>`
	};
}
