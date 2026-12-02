import { describe, it, expect } from 'vitest';
import cartReducer, {
  addCartItem,
  clearCart,
  getCartGroupId,
  removeCartItem,
  selectCartCount,
  setCartItems,
  updateCartItemDates,
  updateCartItemVariant,
  updateCartQuantity,
} from '../cartSlice';

describe('cartSlice (risk-based unit & boundary tests)', () => {
  it('merges duplicate SKU on addCartItem and refreshes event discount metadata', () => {
    const initial = {
      items: [
        {
          cartId: 'c1',
          id: 10,
          costumeItemId: 100,
          sku: 'AF-01',
          name: 'Áo dài đỏ',
          size: 'M',
          color: 'Đỏ',
          quantity: 1,
          unitPrice: 200000,
          discountPercent: 0,
        },
      ],
    };

    const next = cartReducer(
      initial,
      addCartItem({
        id: 10,
        costumeItemId: 100,
        sku: 'AF-01',
        name: 'Áo dài đỏ',
        size: 'M',
        color: 'Đỏ',
        quantity: 2,
        unitPrice: 160000,
        discountPercent: 20,
        eventName: 'Tết Sale',
      })
    );

    expect(next.items).toHaveLength(1);
    expect(next.items[0].quantity).toBe(3);
    expect(next.items[0].unitPrice).toBe(160000);
    expect(next.items[0].discountPercent).toBe(20);
    expect(next.items[0].eventName).toBe('Tết Sale');
  });

  it('removes item when updateCartQuantity drops below 1 (boundary: 0 vs 1)', () => {
    const initial = {
      items: [{ cartId: 'c1', name: 'Vest', quantity: 2 }],
    };

    const kept = cartReducer(initial, updateCartQuantity({ cartId: 'c1', quantity: 1 }));
    expect(kept.items).toHaveLength(1);
    expect(kept.items[0].quantity).toBe(1);

    const removed = cartReducer(kept, updateCartQuantity({ cartId: 'c1', quantity: 0 }));
    expect(removed.items).toHaveLength(0);
  });

  it('groups identical backend DTO variants and sums rentalFee, deposit, and subtotal', () => {
    const backendDtos = [
      {
        id: 1,
        costumeId: 5,
        costumeItemId: 501,
        costumeName: 'Áo dài gấm',
        size: 'M',
        color: 'Vàng',
        sku: 'AF-501',
        rentalFee: 150000,
        originalRentalFee: 200000,
        discountAmount: 50000,
        deposit: 500000,
        subtotal: 650000,
      },
      {
        id: 2,
        costumeId: 5,
        costumeItemId: 502,
        costumeName: 'Áo dài gấm',
        size: 'M',
        color: 'Vàng',
        sku: 'AF-502',
        rentalFee: 150000,
        originalRentalFee: 200000,
        discountAmount: 50000,
        deposit: 500000,
        subtotal: 650000,
      },
    ];

    const state = cartReducer({ items: [] }, setCartItems(backendDtos));

    expect(state.items).toHaveLength(1);
    expect(state.items[0].cartId).toBe(getCartGroupId(backendDtos[0]));
    expect(state.items[0].quantity).toBe(2);
    expect(state.items[0].cartItemIds).toEqual([1, 2]);
    expect(state.items[0].rentalFee).toBe(300000);
    expect(state.items[0].deposit).toBe(1000000);
    expect(state.items[0].subtotal).toBe(1300000);
    expect(selectCartCount({ cart: state })).toBe(2);
  });

  it('updates rental dates, variant metadata, and clears cart cleanly', () => {
    let state = {
      items: [{ cartId: 'c1', size: 'S', color: 'Trắng', quantity: 1 }],
    };

    state = cartReducer(
      state,
      updateCartItemDates({
        cartId: 'c1',
        rentalStartDate: '2026-12-10',
        rentalEndDate: '2026-12-12',
      })
    );
    expect(state.items[0].rentalStartDate).toBe('2026-12-10');
    expect(state.items[0].rentalEndDate).toBe('2026-12-12');

    state = cartReducer(
      state,
      updateCartItemVariant({ cartId: 'c1', size: 'L', color: 'Đen', quantity: 2 })
    );
    expect(state.items[0].meta).toBe('L • Đen');
    expect(state.items[0].quantity).toBe(2);

    state = cartReducer(state, removeCartItem('c1'));
    expect(state.items).toHaveLength(0);

    state = cartReducer({ items: [{ cartId: 'x', quantity: 1 }] }, clearCart());
    expect(state.items).toEqual([]);
  });
});
