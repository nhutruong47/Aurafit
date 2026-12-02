/**
 * Dynamic Schema.org JSON-LD helpers for SEO, AEO, and GEO.
 */

export function upsertJsonLd(id, data) {
  if (typeof document === 'undefined' || !data) return;
  const scriptId = `jsonld-${id}`;
  let script = document.getElementById(scriptId);
  if (!script) {
    script = document.createElement('script');
    script.id = scriptId;
    script.type = 'application/ld+json';
    document.head.appendChild(script);
  }
  script.textContent = JSON.stringify(data);
}

export function removeJsonLd(id) {
  if (typeof document === 'undefined') return;
  const script = document.getElementById(`jsonld-${id}`);
  if (script) {
    script.remove();
  }
}

export function buildProductJsonLd(product, reviewSummary, pageUrl) {
  if (!product?.name) return null;

  const images = Array.isArray(product.imageUrls) && product.imageUrls.length > 0
    ? product.imageUrls.filter(Boolean)
    : product.imageUrl
      ? [product.imageUrl]
      : [];

  const price = Number(product.effectiveRentalPrice ?? product.rentalPrice ?? product.priceValue ?? 0);
  const inStock = product.availableCount === undefined
    ? true
    : Number(product.availableCount) > 0;

  const schema = {
    '@context': 'https://schema.org',
    '@type': 'Product',
    name: product.name,
    description: product.description || `Thuê ${product.name} tại AuraFit.`,
    sku: product.sku || String(product.id || ''),
    brand: {
      '@type': 'Brand',
      name: 'AuraFit',
    },
    offers: {
      '@type': 'Offer',
      url: pageUrl,
      priceCurrency: 'VND',
      price: Number.isFinite(price) ? price : 0,
      availability: inStock
        ? 'https://schema.org/InStock'
        : 'https://schema.org/OutOfStock',
      itemCondition: 'https://schema.org/UsedCondition',
    },
  };

  if (images.length > 0) {
    schema.image = images;
  }

  const totalCount = Number(reviewSummary?.totalCount || 0);
  const averageRating = Number(reviewSummary?.averageRating || 0);
  if (totalCount > 0 && averageRating > 0) {
    schema.aggregateRating = {
      '@type': 'AggregateRating',
      ratingValue: Number(averageRating.toFixed(1)),
      reviewCount: totalCount,
    };
  }

  return schema;
}

export function buildFaqJsonLd(faqSections = []) {
  const mainEntity = faqSections
    .flatMap((section) => section?.questions || [])
    .filter((item) => item?.question && item?.answer)
    .map((item) => ({
      '@type': 'Question',
      name: item.question,
      acceptedAnswer: {
        '@type': 'Answer',
        text: item.answer,
      },
    }));

  if (mainEntity.length === 0) return null;

  return {
    '@context': 'https://schema.org',
    '@type': 'FAQPage',
    mainEntity,
  };
}

export function buildBreadcrumbJsonLd(items = []) {
  if (!Array.isArray(items) || items.length === 0) return null;

  return {
    '@context': 'https://schema.org',
    '@type': 'BreadcrumbList',
    itemListElement: items.map((item, index) => ({
      '@type': 'ListItem',
      position: index + 1,
      name: item.name,
      item: item.url,
    })),
  };
}
