import { env } from '../config/env';

let initialized = false;

const injectScript = (id, src) => {
  if (typeof document === 'undefined' || document.getElementById(id)) return;
  const script = document.createElement('script');
  script.id = id;
  script.async = true;
  script.src = src;
  document.head.appendChild(script);
};

const pushDataLayer = (payload) => {
  if (typeof window === 'undefined') return;
  window.dataLayer = window.dataLayer || [];
  window.dataLayer.push(payload);
};

const emitGtag = (...args) => {
  if (typeof window === 'undefined') return;
  if (typeof window.gtag === 'function') {
    window.gtag(...args);
  }
};

/**
 * Lazily initializes GA4, Google Ads (gtag.js), and/or Google Tag Manager
 * only when their respective environment variables are configured.
 */
export function initAnalytics(config = env) {
  if (initialized || typeof window === 'undefined') return;
  const { ga4MeasurementId, googleAdsId, gtmId } = config;
  if (!ga4MeasurementId && !googleAdsId && !gtmId) return;

  initialized = true;
  window.dataLayer = window.dataLayer || [];

  if (gtmId) {
    window.dataLayer.push({ 'gtm.start': Date.now(), event: 'gtm.js' });
    injectScript('aurafit-gtm', `https://www.googletagmanager.com/gtm.js?id=${encodeURIComponent(gtmId)}`);
  }

  const primaryGtagId = ga4MeasurementId || googleAdsId;
  if (primaryGtagId) {
    window.gtag = window.gtag || function gtag() {
      window.dataLayer.push(arguments);
    };
    window.gtag('js', new Date());
    if (ga4MeasurementId) {
      window.gtag('config', ga4MeasurementId, { send_page_view: false });
    }
    if (googleAdsId) {
      window.gtag('config', googleAdsId);
    }
    injectScript(
      'aurafit-gtag',
      `https://www.googletagmanager.com/gtag/js?id=${encodeURIComponent(primaryGtagId)}`
    );
  }
}

export function trackPageView(pathname, title = typeof document !== 'undefined' ? document.title : '') {
  if (typeof window === 'undefined') return;
  const payload = {
    page_path: pathname,
    page_title: title,
    page_location: `${window.location.origin}${pathname}`,
  };
  emitGtag('event', 'page_view', payload);
  if (env.gtmId) {
    pushDataLayer({ event: 'page_view', ...payload });
  }
}

export function trackViewItem(product) {
  if (!product?.id && !product?.name) return;
  const value = Number(product.effectiveRentalPrice ?? product.rentalPrice ?? product.priceValue ?? 0);
  const payload = {
    currency: 'VND',
    value: Number.isFinite(value) ? value : 0,
    items: [
      {
        item_id: String(product.id || product.sku || ''),
        item_name: product.name || 'Trang phục AuraFit',
        item_category: product.categoryName || product.category || 'Costume',
        price: Number.isFinite(value) ? value : 0,
        quantity: 1,
      },
    ],
  };
  emitGtag('event', 'view_item', payload);
  if (env.gtmId) {
    pushDataLayer({ event: 'view_item', ecommerce: payload });
  }
}

export function trackAddToCart(item) {
  if (!item?.name) return;
  const price = Number(item.unitPrice ?? item.rentalFee ?? item.priceValue ?? 0);
  const quantity = Number(item.quantity || 1);
  const payload = {
    currency: 'VND',
    value: Number.isFinite(price * quantity) ? price * quantity : 0,
    items: [
      {
        item_id: String(item.costumeId || item.id || item.sku || ''),
        item_name: item.name,
        item_category: item.category || 'Costume',
        item_variant: [item.size, item.color].filter(Boolean).join(' / ') || undefined,
        price: Number.isFinite(price) ? price : 0,
        quantity,
      },
    ],
  };
  emitGtag('event', 'add_to_cart', payload);
  if (env.gtmId) {
    pushDataLayer({ event: 'add_to_cart', ecommerce: payload });
  }
}

export function trackPurchase(order, config = env) {
  if (!order?.id) return;
  const value = Number(order.finalAmount ?? order.totalPrice ?? order.totalRentalPrice ?? 0);
  const items = (order.details || []).map((detail) => ({
    item_id: String(detail.costumeItemId || detail.sku || detail.id || ''),
    item_name: detail.costumeName || 'Trang phục AuraFit',
    item_variant: [detail.size, detail.color].filter(Boolean).join(' / ') || undefined,
    price: Number(detail.subtotal ?? detail.price ?? 0),
    quantity: 1,
  }));

  const payload = {
    transaction_id: String(order.id),
    currency: 'VND',
    value: Number.isFinite(value) ? value : 0,
    items,
  };

  emitGtag('event', 'purchase', payload);

  if (config.googleAdsId && config.googleAdsPurchaseLabel) {
    emitGtag('event', 'conversion', {
      send_to: `${config.googleAdsId}/${config.googleAdsPurchaseLabel}`,
      value: payload.value,
      currency: 'VND',
      transaction_id: payload.transaction_id,
    });
  }

  if (config.gtmId) {
    pushDataLayer({ event: 'purchase', ecommerce: payload });
  }
}
