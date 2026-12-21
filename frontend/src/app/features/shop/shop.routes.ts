import { Routes } from '@angular/router';

/** Negozio online: pubblico, con un proprio layout (menu, ricerca, carrello e footer aziendale). */
export default [
  {
    path: '',
    loadComponent: () => import('./shop-layout').then((m) => m.ShopLayout),
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Negozio',
        loadComponent: () => import('./shop-home').then((m) => m.ShopHome),
      },
      {
        path: 'c/:category/:slug',
        title: 'Categoria',
        loadComponent: () => import('./shop-list').then((m) => m.ShopList),
      },
      {
        path: 'search',
        title: 'Cerca',
        loadComponent: () => import('./shop-list').then((m) => m.ShopList),
      },
      {
        path: 'p/:code/:slug',
        title: 'Prodotto',
        loadComponent: () => import('./shop-product').then((m) => m.ShopProductPage),
      },
      {
        path: 'cart',
        title: 'Carrello',
        loadComponent: () => import('./shop-cart').then((m) => m.ShopCartPage),
      },
      {
        path: 'checkout',
        title: 'Pagamento',
        loadComponent: () => import('./shop-checkout').then((m) => m.ShopCheckoutPage),
      },
      {
        path: 'order/:token',
        title: 'Il tuo ordine',
        loadComponent: () => import('./shop-order').then((m) => m.ShopOrderPage),
      },
    ],
  },
] satisfies Routes;
