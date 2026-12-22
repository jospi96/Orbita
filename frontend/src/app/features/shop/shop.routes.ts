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
        path: 'cart/recover/:token',
        title: 'Carrello',
        loadComponent: () => import('./shop-cart-recover').then((m) => m.ShopCartRecoverPage),
      },
      {
        path: 'newsletter/confirm/:token',
        title: 'Newsletter',
        data: { confirm: true },
        loadComponent: () => import('./shop-preferences').then((m) => m.ShopPreferencesPage),
      },
      {
        path: 'preferences/:token',
        title: 'Le email che ricevi',
        loadComponent: () => import('./shop-preferences').then((m) => m.ShopPreferencesPage),
      },
      {
        path: 'checkout',
        title: 'Pagamento',
        loadComponent: () => import('./shop-checkout').then((m) => m.ShopCheckoutPage),
      },
      {
        path: 'account',
        title: 'Il tuo account',
        loadComponent: () => import('./shop-account').then((m) => m.ShopAccountPage),
      },
      {
        path: 'account/verify',
        title: 'Conferma email',
        data: { purpose: 'verify' },
        loadComponent: () => import('./shop-account-link').then((m) => m.ShopAccountLinkPage),
      },
      {
        path: 'account/reset',
        title: 'Nuova password',
        data: { purpose: 'reset' },
        loadComponent: () => import('./shop-account-link').then((m) => m.ShopAccountLinkPage),
      },
      {
        path: 'order/:token',
        title: 'Il tuo ordine',
        loadComponent: () => import('./shop-order').then((m) => m.ShopOrderPage),
      },
      {
        path: 'quote/:token',
        title: 'Il tuo preventivo',
        loadComponent: () => import('./shop-quote').then((m) => m.ShopQuotePage),
      },
    ],
  },
] satisfies Routes;
