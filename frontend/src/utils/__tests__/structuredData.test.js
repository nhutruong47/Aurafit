import { describe, it, expect } from 'vitest';
import {
  buildBreadcrumbJsonLd,
  buildFaqJsonLd,
  buildProductJsonLd,
} from '../structuredData';

describe('structuredData (SEO / AEO / GEO JSON-LD builders)', () => {
  it('builds Product JSON-LD with VND Offer and AggregateRating', () => {
    const schema = buildProductJsonLd(
      {
        id: 42,
        name: 'Áo dài gấm đỏ',
        description: 'Áo dài cao cấp chụp kỷ yếu',
        effectiveRentalPrice: 250000,
        availableCount: 3,
        imageUrls: ['https://res.cloudinary.com/demo/aodai.webp'],
      },
      { averageRating: 4.86, totalCount: 12 },
      'https://aurafitstore.vercel.app/products/42'
    );

    expect(schema['@type']).toBe('Product');
    expect(schema.offers).toMatchObject({
      priceCurrency: 'VND',
      price: 250000,
      availability: 'https://schema.org/InStock',
    });
    expect(schema.aggregateRating).toEqual({
      '@type': 'AggregateRating',
      ratingValue: 4.9,
      reviewCount: 12,
    });
  });

  it('marks Product as OutOfStock when availableCount is 0 and omits empty rating', () => {
    const schema = buildProductJsonLd(
      { id: 7, name: 'Cosplay Ninja', rentalPrice: 300000, availableCount: 0 },
      { averageRating: 0, totalCount: 0 },
      'https://aurafitstore.vercel.app/products/7'
    );

    expect(schema.offers.availability).toBe('https://schema.org/OutOfStock');
    expect(schema.aggregateRating).toBeUndefined();
  });

  it('builds FAQPage and BreadcrumbList JSON-LD cleanly', () => {
    const faq = buildFaqJsonLd([
      {
        id: 'shipping',
        questions: [
          { question: 'Thuê bao lâu?', answer: 'Tiêu chuẩn 4 ngày.' },
        ],
      },
    ]);
    expect(faq['@type']).toBe('FAQPage');
    expect(faq.mainEntity).toHaveLength(1);
    expect(faq.mainEntity[0].acceptedAnswer.text).toBe('Tiêu chuẩn 4 ngày.');

    const breadcrumb = buildBreadcrumbJsonLd([
      { name: 'Trang chủ', url: 'https://aurafitstore.vercel.app/' },
      { name: 'Bộ sưu tập', url: 'https://aurafitstore.vercel.app/catalog' },
    ]);
    expect(breadcrumb['@type']).toBe('BreadcrumbList');
    expect(breadcrumb.itemListElement[1]).toMatchObject({ position: 2, name: 'Bộ sưu tập' });
  });
});
