import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, AlertTriangle, Loader2, ShieldCheck, X } from 'lucide-react';
import { AdminDashboardView } from './components/AdminDashboardView';
import { AuthPanel } from './components/AuthModal';
import { CartDrawer } from './components/CartDrawer';
import { CheckoutView } from './components/CheckoutView';
import { CustomerOrdersView } from './components/CustomerOrdersView';
import { Navbar, type ActiveRoute } from './components/Navbar';
import { ProfileView } from './components/ProfileView';
import { ReceiptView } from './components/ReceiptView';
import { StorefrontView } from './components/StorefrontView';
import {
  api,
  getStoredToken,
  setOnUnauthorized,
  setStoredToken,
} from './lib/api';
import type {
  CartCalculation,
  CartItem,
  Category,
  Order,
  Product,
  User,
} from './types';

const CART_STORAGE_KEY = 'mt_cart_items';

function loadStoredCart(): CartItem[] {
  try {
    const raw = localStorage.getItem(CART_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export default function App() {
  const [route, setRoute] = useState<ActiveRoute>('storefront');
  const [user, setUser] = useState<User | null>(null);
  const [checkingAuth, setCheckingAuth] = useState<boolean>(() =>
    Boolean(getStoredToken())
  );
  const [authModalMode, setAuthModalMode] = useState<'login' | 'register' | null>(null);

  // Catalog state
  const [categories, setCategories] = useState<Category[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [loadingCatalog, setLoadingCatalog] = useState(true);
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | null>(null);
  const [sortBy, setSortBy] = useState('relevancia');

  // Cart state
  const [cart, setCart] = useState<CartItem[]>(loadStoredCart);
  const [cartCalc, setCartCalc] = useState<CartCalculation | null>(null);
  const [loadingCart, setLoadingCart] = useState(false);
  const [cartOpen, setCartOpen] = useState(false);

  // Active receipt order
  const [activeOrder, setActiveOrder] = useState<Order | null>(null);

  // Toast notification
  const [toast, setToast] = useState<{
    type: 'success' | 'warning';
    message: string;
  } | null>(null);

  const showToast = useCallback(
    (type: 'success' | 'warning', message: string) => {
      setToast({ type, message });
    },
    []
  );

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 3500);
    return () => clearTimeout(t);
  }, [toast]);

  // Global 401 session expiration handler
  useEffect(() => {
    setOnUnauthorized(() => {
      setUser(null);
      setActiveOrder(null);
      setRoute((current) =>
        current === 'admin' || current === 'orders' || current === 'profile' || current === 'receipt'
          ? 'storefront'
          : current
      );
      showToast('warning', 'Tu sesión expiró. Por favor inicia sesión nuevamente.');
    });
    return () => setOnUnauthorized(null);
  }, [showToast]);

  // Restore session if JWT exists
  useEffect(() => {
    const token = getStoredToken();
    if (!token) {
      setCheckingAuth(false);
      return;
    }
    api
      .me()
      .then((res) => setUser(res.usuario))
      .catch(() => {
        setStoredToken(null);
        setUser(null);
      })
      .finally(() => {
        setCheckingAuth(false);
      });
  }, []);

  // Load categories
  const loadCategories = useCallback(async () => {
    if (!user) return;
    try {
      const res = await api.getPublicCategories();
      setCategories(res.categorias);
    } catch {
      // handled gracefully in catalog view
    }
  }, [user]);

  // Load products
  const loadProducts = useCallback(async () => {
    if (!user) return;
    setLoadingCatalog(true);
    try {
      const res = await api.getPublicProducts({
        q: searchQuery,
        categoriaId: selectedCategoryId,
        sort: sortBy,
      });
      setProducts(res.productos);
    } catch {
      showToast('warning', 'No se pudo conectar con el servidor del catálogo.');
    } finally {
      setLoadingCatalog(false);
    }
  }, [user, searchQuery, selectedCategoryId, sortBy, showToast]);

  useEffect(() => {
    loadCategories();
  }, [loadCategories]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  // Sync cart with localStorage & recalculate on server
  const refreshCartCalculation = useCallback(async (items: CartItem[]) => {
    try {
      localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(items));
    } catch {
      // ignore
    }
    if (items.length === 0) {
      setCartCalc({
        items: [],
        subtotal: 0,
        impuestos: 0,
        costoEnvio: 0,
        umbralEnvioGratis: 150000,
        total: 0,
        tieneProblemasStock: false,
      });
      return;
    }
    setLoadingCart(true);
    try {
      const calc = await api.calculateCart(items);
      setCartCalc(calc);
    } catch {
      // keep previous calculation if offline momentarily
    } finally {
      setLoadingCart(false);
    }
  }, []);

  useEffect(() => {
    refreshCartCalculation(cart);
  }, [cart, refreshCartCalculation]);

  const handleAddToCart = (product: Product, qty = 1) => {
    if (product.stock <= 0) {
      showToast('warning', 'Este producto está agotado.');
      return;
    }
    setCart((prev) => {
      const existing = prev.find((i) => i.productoId === product.id);
      const currentQty = existing?.cantidad ?? 0;
      const desired = currentQty + qty;
      if (desired > product.stock) {
        showToast(
          'warning',
          `Solo quedan ${product.stock} unidades disponibles de ${product.nombre}.`
        );
        if (currentQty >= product.stock) return prev;
        return existing
          ? prev.map((i) =>
              i.productoId === product.id
                ? { ...i, cantidad: product.stock }
                : i
            )
          : [...prev, { productoId: product.id, cantidad: product.stock }];
      }
      showToast('success', `${product.nombre} agregado al carrito.`);
      if (existing) {
        return prev.map((i) =>
          i.productoId === product.id ? { ...i, cantidad: desired } : i
        );
      }
      return [...prev, { productoId: product.id, cantidad: desired }];
    });
  };

  const handleUpdateQty = (productoId: number, nextQty: number) => {
    if (nextQty <= 0) {
      setCart((prev) => prev.filter((i) => i.productoId !== productoId));
      return;
    }
    const lineInfo = cartCalc?.items.find((i) => i.productoId === productoId);
    if (lineInfo && nextQty > lineInfo.stockDisponible) {
      showToast(
        'warning',
        `Solo quedan ${lineInfo.stockDisponible} unidades disponibles.`
      );
      return;
    }
    setCart((prev) =>
      prev.map((i) =>
        i.productoId === productoId ? { ...i, cantidad: nextQty } : i
      )
    );
  };

  const handleRemoveItem = (productoId: number) => {
    setCart((prev) => prev.filter((i) => i.productoId !== productoId));
  };

  const handleClearCart = () => {
    setCart([]);
  };

  const handleNavigate = (target: ActiveRoute) => {
    if (target === 'admin') {
      if (!user || user.rol !== 'ADMIN') {
        showToast('warning', 'Acceso no autorizado.');
        setRoute('storefront');
        return;
      }
    }
    if ((target === 'orders' || target === 'profile') && !user) {
      setAuthModalMode('login');
      return;
    }
    setRoute(target);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleAuthSuccess = (loggedUser: User) => {
    setUser(loggedUser);
    setAuthModalMode(null);
    setRoute('storefront');
    showToast('success', `Bienvenido, ${loggedUser.nombresCompletos}.`);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleLogout = () => {
    setStoredToken(null);
    setUser(null);
    setActiveOrder(null);
    setCartOpen(false);
    setRoute('storefront');
    showToast('success', 'Sesión cerrada de forma segura.');
  };

  const handleOrderCompleted = (order: Order) => {
    setCart([]);
    setActiveOrder(order);
    setRoute('receipt');
    loadProducts();
    showToast('success', `Pedido ${order.codigoOrden} confirmado.`);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleViewReceipt = async (order: Order) => {
    try {
      const res = await api.getReceipt(order.id);
      setActiveOrder(res.pedido);
      setRoute('receipt');
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch {
      showToast('warning', 'No fue posible abrir el comprobante.');
    }
  };

  const totalCartUnits = cart.reduce((acc, item) => acc + item.cantidad, 0);

  const toastElement = toast ? (
    <div
      role="status"
      aria-live="polite"
      className={`no-print fixed bottom-4 left-4 right-4 sm:left-auto sm:right-5 sm:bottom-5 z-50 sm:max-w-sm px-4 py-3 rounded-xl border shadow-lg flex items-center gap-2.5 text-sm font-semibold ${
        toast.type === 'success'
          ? 'bg-[#0F172A] text-white border-[#1E293B]'
          : 'bg-[#FEF3C7] text-[#92400E] border-[#FDE68A]'
      }`}
    >
      {toast.type === 'success' ? (
        <CheckCircle2 className="w-4 h-4 text-[#68DBA9] shrink-0" aria-hidden="true" />
      ) : (
        <AlertTriangle className="w-4 h-4 text-[#D97706] shrink-0" aria-hidden="true" />
      )}
      <span className="flex-1 min-w-0">{toast.message}</span>
      <button
        type="button"
        onClick={() => setToast(null)}
        aria-label="Cerrar aviso"
        className="min-w-[36px] min-h-[36px] flex items-center justify-center opacity-70 hover:opacity-100 cursor-pointer"
      >
        <X className="w-4 h-4" aria-hidden="true" />
      </button>
    </div>
  ) : null;

  if (checkingAuth) {
    return (
      <div className="min-h-dvh flex flex-col items-center justify-center bg-[#f2f4f5] text-[#332f2d] p-4">
        <Loader2 className="w-8 h-8 animate-spin text-[#5433eb] mb-3" aria-hidden="true" />
        <p className="text-sm font-semibold text-[#64748B]">Verificando sesión...</p>
      </div>
    );
  }

  if (!user) {
    return (
      <div className="min-h-dvh flex flex-col bg-[#f2f4f5] text-[#332f2d]">
        {toastElement}
        <main className="flex-1 flex flex-col items-center justify-center px-4 py-8 sm:py-12">
          <div className="w-full max-w-md space-y-6">
            <div className="text-center space-y-2">
              <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white border border-[#ebebeb] text-xs font-semibold text-[#047857] shadow-xs">
                <ShieldCheck className="w-3.5 h-3.5" aria-hidden="true" />
                <span>Comercio Local Verificado en Colombia</span>
              </div>
              <h1 className="text-3xl font-black tracking-tight text-[#000000]">
                Mercado Trust
              </h1>
              <p className="text-sm text-[#475569]">
                Inicia sesión o crea una cuenta para explorar el catálogo y realizar tus compras.
              </p>
            </div>

            <div className="bg-white rounded-2xl border border-[#E2E8F0] p-5 sm:p-6 shadow-xl">
              <AuthPanel
                embedded
                initialMode="login"
                onSuccess={handleAuthSuccess}
              />
            </div>
          </div>
        </main>
        <footer className="border-t border-[#ebebeb] bg-white">
          <div className="max-w-[1280px] mx-auto px-4 sm:px-8 py-5 flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-[#475569] text-center sm:text-left">
            <span>© {new Date().getFullYear()} Mercado Trust · Comercio Local Transaccional en Colombia</span>
            <span>Precios en Pesos Colombianos (COP) · Ley 1581 de 2012</span>
          </div>
        </footer>
      </div>
    );
  }

  return (
    <div className="min-h-dvh flex flex-col bg-[#f2f4f5] text-[#332f2d]">
      <Navbar
        route={route}
        user={user}
        cartCount={totalCartUnits}
        onNavigate={handleNavigate}
        onOpenCart={() => setCartOpen(true)}
        onOpenAuth={(mode) => setAuthModalMode(mode)}
        onLogout={handleLogout}
      />

      {/* Toast flotante */}
      {toastElement}

      <div className="flex-1 min-w-0">
        {route === 'storefront' && (
          <StorefrontView
            products={products}
            categories={categories}
            loading={loadingCatalog}
            searchQuery={searchQuery}
            selectedCategoryId={selectedCategoryId}
            sortBy={sortBy}
            cart={cart}
            onSearchChange={setSearchQuery}
            onCategoryChange={setSelectedCategoryId}
            onSortChange={setSortBy}
            onClearFilters={() => {
              setSearchQuery('');
              setSelectedCategoryId(null);
              setSortBy('relevancia');
            }}
            onAddToCart={handleAddToCart}
            onGoToOrders={() => handleNavigate('orders')}
          />
        )}

        {route === 'checkout' && (
          <CheckoutView
            user={user}
            cart={cart}
            calculation={cartCalc}
            onUpdateQty={handleUpdateQty}
            onRemoveItem={handleRemoveItem}
            onAuthenticated={(u) => setUser(u)}
            onOrderCompleted={handleOrderCompleted}
            onBackToCatalog={() => setRoute('storefront')}
          />
        )}

        {route === 'receipt' && activeOrder && (
          <ReceiptView
            order={activeOrder}
            isAdmin={user?.rol === 'ADMIN'}
            onBackToCatalog={() => setRoute('storefront')}
            onGoToOrders={() => handleNavigate('orders')}
          />
        )}

        {route === 'orders' && user && (
          <CustomerOrdersView
            onViewReceipt={handleViewReceipt}
            onGoToCatalog={() => setRoute('storefront')}
            onOrderCancelled={() => loadProducts()}
          />
        )}

        {route === 'profile' && user && (
          <ProfileView
            user={user}
            onUpdated={(updated) => setUser(updated)}
          />
        )}

        {route === 'admin' && user?.rol === 'ADMIN' && (
          <AdminDashboardView
            onViewReceipt={handleViewReceipt}
            onCatalogMutated={() => {
              loadCategories();
              loadProducts();
            }}
          />
        )}
      </div>

      <footer className="no-print border-t border-[#ebebeb] bg-white mt-14">
        <div className="max-w-[1280px] mx-auto px-4 sm:px-8 py-6 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-[#475569] text-center sm:text-left">
          <span>
            © {new Date().getFullYear()} Mercado Trust · Comercio Local Transaccional en Colombia
          </span>
          <span>
            Precios en Pesos Colombianos (COP) · Tratamiento de datos Ley 1581 de 2012
          </span>
        </div>
      </footer>

      <CartDrawer
        open={cartOpen}
        calculation={cartCalc}
        loading={loadingCart}
        onClose={() => setCartOpen(false)}
        onUpdateQty={handleUpdateQty}
        onRemoveItem={handleRemoveItem}
        onClearCart={handleClearCart}
        onProceedToCheckout={() => {
          setCartOpen(false);
          setRoute('checkout');
          window.scrollTo({ top: 0, behavior: 'smooth' });
        }}
      />

      {authModalMode && (
        <AuthPanel
          initialMode={authModalMode}
          onSuccess={handleAuthSuccess}
          onClose={() => setAuthModalMode(null)}
        />
      )}
    </div>
  );
}
