import { useEffect, useId, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Banknote,
  Check,
  CreditCard,
  Loader2,
  Lock,
  Minus,
  Plus,
  Smartphone,
  Trash2,
} from 'lucide-react';
import { api, ApiError } from '../lib/api';
import { formatCOP, PAYMENT_METHOD_LABELS } from '../lib/format';
import type {
  CartCalculation,
  CartItem,
  Order,
  PaymentMethod,
  User,
} from '../types';
import { AuthPanel } from './AuthModal';
import { ProductImage } from './ProductImage';

interface CheckoutViewProps {
  user: User | null;
  cart: CartItem[];
  calculation: CartCalculation | null;
  onUpdateQty: (productoId: number, nextQty: number) => void;
  onRemoveItem: (productoId: number) => void;
  onAuthenticated: (user: User) => void;
  onOrderCompleted: (order: Order) => void;
  onBackToCatalog: () => void;
}

const STEPS = [
  { num: 1, label: 'Carrito' },
  { num: 2, label: 'Datos y Envío' },
  { num: 3, label: 'Pago' },
  { num: 4, label: 'Confirmación' },
];

export function CheckoutView({
  user,
  cart,
  calculation,
  onUpdateQty,
  onRemoveItem,
  onAuthenticated,
  onOrderCompleted,
  onBackToCatalog,
}: CheckoutViewProps) {
  const [step, setStep] = useState<number>(1);
  const [direccionEntrega, setDireccionEntrega] = useState(
    user?.direccionEnvio ?? ''
  );
  const [telefonoContacto, setTelefonoContacto] = useState(
    user?.telefono ?? ''
  );
  const [metodoPago, setMetodoPago] =
    useState<PaymentMethod>('CONTRAENTREGA');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const uid = useId();

  // Precargar datos del perfil cuando el usuario inicia sesión o actualiza perfil
  useEffect(() => {
    if (user) {
      if (!direccionEntrega) setDireccionEntrega(user.direccionEnvio);
      if (!telefonoContacto) setTelefonoContacto(user.telefono);
    }
  }, [user]);

  if (!calculation || calculation.items.length === 0) {
    return (
      <main className="max-w-[900px] mx-auto px-4 sm:px-8 py-14 text-center">
        <div className="bg-white border border-[#E2E8F0] rounded-2xl p-6 sm:p-10">
          <h1 className="text-xl font-bold text-[#0F172A]">
            No hay productos en tu carrito
          </h1>
          <p className="text-sm text-[#64748B] mt-2 mb-6">
            Para acceder al flujo de Checkout en 4 pasos primero agrega al menos un artículo disponible.
          </p>
          <button
            type="button"
            onClick={onBackToCatalog}
            className="min-h-[48px] px-6 rounded-xl bg-[#5433eb] hover:bg-[#4524db] text-white text-base font-bold shadow-md hover:shadow-lg transition-all cursor-pointer"
          >
            Ir al catálogo
          </button>
        </div>
      </main>
    );
  }

  const handleConfirmOrder = async () => {
    setError(null);
    if (!user) {
      setStep(2);
      setError('Inicia sesión o regístrate para confirmar tu compra.');
      return;
    }
    if (direccionEntrega.trim().length < 5 || telefonoContacto.trim().length < 7) {
      setStep(2);
      setError('Completa una dirección de entrega y teléfono de contacto válidos.');
      return;
    }
    setSubmitting(true);
    try {
      const res = await api.checkout({
        items: cart,
        direccionEntrega: direccionEntrega.trim(),
        telefonoContacto: telefonoContacto.trim(),
        metodoPago,
      });
      onOrderCompleted(res.pedido);
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError('Error al procesar la transacción. Intenta nuevamente.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="max-w-[1280px] mx-auto px-4 sm:px-8 py-6 sm:py-8 space-y-6 sm:space-y-8">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <button
            type="button"
            onClick={onBackToCatalog}
            className="inline-flex items-center gap-1.5 min-h-[40px] text-xs font-semibold text-[#475569] hover:text-[#0F172A] mb-1 cursor-pointer"
          >
            <ArrowLeft className="w-3.5 h-3.5" aria-hidden="true" />
            Seguir comprando
          </button>
          <h1 className="text-2xl font-extrabold text-[#0F172A] tracking-tight">
            Finalizar compra segura
          </h1>
        </div>
      </div>

      {/* Stepper de 4 Pasos (adaptado a móvil 375px y escritorio) */}
      <nav
        aria-label="Progreso del checkout"
        className="bg-white border border-[#E2E8F0] rounded-xl p-4 sm:p-5"
      >
        <ol className="grid grid-cols-2 sm:grid-cols-4 gap-3 sm:gap-4 items-center">
          {STEPS.map((s, index) => {
            const completed = step > s.num;
            const active = step === s.num;
            return (
              <li
                key={s.num}
                aria-current={active ? 'step' : undefined}
                className="flex items-center gap-2 sm:gap-3 min-w-0"
              >
                <button
                  type="button"
                  disabled={s.num > step}
                  onClick={() => s.num < step && setStep(s.num)}
                  className={`flex items-center gap-2 text-left w-full min-h-[44px] min-w-0 ${
                    s.num <= step ? 'cursor-pointer' : 'cursor-default'
                  }`}
                >
                  <span
                    className={`w-8 h-8 rounded-full flex items-center justify-center text-xs font-bold shrink-0 transition-colors ${
                      completed
                        ? 'bg-[#D1FAE5] text-[#059669]'
                        : active
                        ? 'bg-[#5433eb] text-white'
                        : 'bg-[#E2E8F0] text-[#64748B]'
                    }`}
                  >
                    {completed ? <Check className="w-4 h-4" strokeWidth={2.5} aria-hidden="true" /> : s.num}
                  </span>
                  <span
                    className={`text-xs sm:text-sm truncate ${
                      active
                        ? 'font-bold text-[#0F172A]'
                        : completed
                        ? 'font-semibold text-[#065F46]'
                        : 'font-medium text-[#64748B]'
                    }`}
                  >
                    {s.label}
                  </span>
                </button>
                {index < STEPS.length - 1 && (
                  <div
                    className={`hidden sm:block flex-1 h-[2px] ${
                      step > s.num ? 'bg-[#059669]' : 'bg-[#E2E8F0]'
                    }`}
                  />
                )}
              </li>
            );
          })}
        </ol>
      </nav>

      {error && (
        <div
          role="alert"
          aria-live="assertive"
          className="px-4 py-3 rounded-lg bg-[#FEE2E2] border border-[#FECACA] text-[#991B1B] text-sm font-medium"
        >
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 lg:gap-8 items-start">
        {/* Columna izquierda: Contenido del paso activo */}
        <div className="lg:col-span-8 bg-white border border-[#E2E8F0] rounded-2xl p-4 sm:p-8 min-w-0">
          {/* PASO 1: REVISIÓN DE CARRITO */}
          {step === 1 && (
            <div className="space-y-6">
              <div>
                <h2 className="text-lg font-bold text-[#0F172A]">
                  1. Revisa los productos de tu pedido
                </h2>
                <p className="text-sm text-[#64748B] mt-1">
                  Verifica cantidades antes de confirmar tu dirección de entrega.
                </p>
              </div>

              <div className="divide-y divide-[#E2E8F0]">
                {calculation.items.map((item) => (
                  <div
                    key={item.productoId}
                    className="py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
                  >
                    <div className="flex items-center gap-3 sm:gap-4 min-w-0">
                      <div className="w-16 h-16 rounded-lg bg-[#F1F5F9] overflow-hidden border border-[#E2E8F0] shrink-0">
                        <ProductImage
                          src={item.imagenUrl}
                          alt={item.nombre}
                          className="w-full h-full object-cover"
                        />
                      </div>
                      <div className="min-w-0">
                        <h3 className="text-sm font-bold text-[#0F172A] break-words">
                          {item.nombre}
                        </h3>
                        <p className="text-xs text-[#64748B] tabular-nums mt-0.5">
                          {formatCOP(item.precioUnitario)} c/u · Disponibles:{' '}
                          {item.stockDisponible}
                        </p>
                        {item.advertencia && (
                          <p className="text-xs font-medium text-[#92400E] mt-1">
                            {item.advertencia}
                          </p>
                        )}
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center justify-between sm:justify-end gap-3 shrink-0">
                      <div className="inline-flex items-center border border-[#ebebeb] rounded-xl bg-white shadow-xs">
                        <button
                          type="button"
                          onClick={() =>
                            onUpdateQty(item.productoId, item.cantidadSolicitada - 1)
                          }
                          aria-label={`Restar unidad de ${item.nombre}`}
                          className="w-10 h-10 flex items-center justify-center hover:bg-[#f2f4f5] rounded-l-xl cursor-pointer text-sm font-bold transition-colors"
                        >
                          <Minus className="w-3.5 h-3.5" aria-hidden="true" />
                        </button>
                        <span className="w-10 text-center text-sm font-extrabold tabular-nums">
                          {item.cantidadSolicitada}
                        </span>
                        <button
                          type="button"
                          onClick={() =>
                            onUpdateQty(item.productoId, item.cantidadSolicitada + 1)
                          }
                          aria-label={`Sumar unidad de ${item.nombre}`}
                          className="w-10 h-10 flex items-center justify-center hover:bg-[#f2f4f5] rounded-r-xl cursor-pointer text-sm font-bold transition-colors"
                        >
                          <Plus className="w-3.5 h-3.5" aria-hidden="true" />
                        </button>
                      </div>

                      <div className="flex items-center gap-2">
                        <span className="text-base font-extrabold text-[#332f2d] tabular-nums text-right">
                          {formatCOP(item.subtotalLinea)}
                        </span>

                        <button
                          type="button"
                          onClick={() => onRemoveItem(item.productoId)}
                          className="min-w-[40px] min-h-[40px] flex items-center justify-center text-[#787574] hover:text-[#BA1A1A] hover:bg-red-50 rounded-lg cursor-pointer transition-colors"
                          aria-label={`Eliminar ${item.nombre}`}
                        >
                          <Trash2 className="w-4 h-4" aria-hidden="true" />
                        </button>
                      </div>
                    </div>
                  </div>
                ))}
              </div>

              <div className="pt-4 flex justify-end">
                <button
                  type="button"
                  disabled={calculation.tieneProblemasStock}
                  onClick={() => {
                    setError(null);
                    setStep(2);
                  }}
                  className="w-full sm:w-auto min-h-[52px] px-6 sm:px-8 rounded-xl bg-[#5433eb] hover:bg-[#4524db] disabled:bg-[#ebebeb] disabled:text-[#acb0aa] disabled:cursor-not-allowed text-white text-base font-bold inline-flex items-center justify-center gap-2.5 shadow-md hover:shadow-lg active:scale-[0.99] transition-all cursor-pointer"
                >
                  <span>Continuar a Datos y Envío</span>
                  <ArrowRight className="w-5 h-5" aria-hidden="true" />
                </button>
              </div>
            </div>
          )}

          {/* PASO 2: DATOS Y ENVÍO (O INTERCEPCIÓN DE LOGIN) */}
          {step === 2 && (
            <div className="space-y-6">
              <div>
                <h2 className="text-lg font-bold text-[#0F172A]">
                  2. Datos de contacto y entrega
                </h2>
                <p className="text-sm text-[#64748B] mt-1">
                  {user
                    ? 'Tus datos predeterminados se han precargado automáticamente.'
                    : 'Inicia sesión o crea tu cuenta para continuar con el envío.'}
                </p>
              </div>

              {!user ? (
                <div className="pt-2">
                  <AuthPanel
                    embedded
                    initialMode="login"
                    onSuccess={(loggedUser) => {
                      onAuthenticated(loggedUser);
                      setDireccionEntrega(loggedUser.direccionEnvio);
                      setTelefonoContacto(loggedUser.telefono);
                      setError(null);
                    }}
                  />
                </div>
              ) : (
                <div className="space-y-4">
                  <div className="p-4 rounded-lg bg-[#F8FAFC] border border-[#E2E8F0] flex flex-wrap items-center justify-between gap-2">
                    <div className="min-w-0">
                      <span className="text-xs text-[#64748B] block">
                        Comprador autenticado
                      </span>
                      <span className="text-sm font-bold text-[#0F172A] break-words">
                        {user.nombresCompletos} · {user.correo}
                      </span>
                    </div>
                    <span className="text-xs font-semibold text-[#065F46] bg-[#D1FAE5] px-2.5 py-1 rounded-full shrink-0">
                      Sesión verificada
                    </span>
                  </div>

                  <div>
                    <label
                      htmlFor={`${uid}-address`}
                      className="block text-xs font-semibold text-[#0F172A] mb-1.5"
                    >
                      Dirección completa de entrega *
                    </label>
                    <input
                      id={`${uid}-address`}
                      name="direccionEntrega"
                      type="text"
                      required
                      autoComplete="street-address"
                      value={direccionEntrega}
                      onChange={(e) => setDireccionEntrega(e.target.value)}
                      placeholder="Ej. Calle 18 # 32-14 Barrio Altico, Neiva"
                      className="w-full min-h-[48px] px-3.5 rounded-lg border border-[#CBD5E1] text-base sm:text-sm text-[#0F172A] focus:outline-none focus:border-[#5433eb] focus:ring-3 focus:ring-[#5433eb]/15"
                    />
                  </div>

                  <div>
                    <label
                      htmlFor={`${uid}-tel`}
                      className="block text-xs font-semibold text-[#0F172A] mb-1.5"
                    >
                      Teléfono de contacto para el domiciliario *
                    </label>
                    <input
                      id={`${uid}-tel`}
                      name="telefonoContacto"
                      type="tel"
                      required
                      autoComplete="tel"
                      inputMode="tel"
                      value={telefonoContacto}
                      onChange={(e) => setTelefonoContacto(e.target.value)}
                      placeholder="Ej. 315 742 3319"
                      className="w-full min-h-[48px] px-3.5 rounded-lg border border-[#CBD5E1] text-base sm:text-sm text-[#0F172A] focus:outline-none focus:border-[#5433eb] focus:ring-3 focus:ring-[#5433eb]/15"
                    />
                  </div>

                  <div className="pt-4 flex flex-col-reverse sm:flex-row sm:items-center sm:justify-between gap-3">
                    <button
                      type="button"
                      onClick={() => setStep(1)}
                      className="w-full sm:w-auto min-h-[48px] px-6 rounded-xl border border-[#ebebeb] text-sm sm:text-base font-bold text-[#332f2d] hover:bg-[#f2f4f5] transition-all cursor-pointer"
                    >
                      Volver
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        if (direccionEntrega.trim().length < 5) {
                          setError('Ingresa una dirección de entrega válida (mínimo 5 caracteres).');
                          return;
                        }
                        if (telefonoContacto.trim().length < 7) {
                          setError('Ingresa un número de teléfono válido (mínimo 7 dígitos).');
                          return;
                        }
                        setError(null);
                        setStep(3);
                      }}
                      className="w-full sm:w-auto min-h-[52px] px-6 sm:px-8 rounded-xl bg-[#5433eb] hover:bg-[#4524db] text-white text-base font-bold inline-flex items-center justify-center gap-2.5 shadow-md hover:shadow-lg active:scale-[0.99] transition-all cursor-pointer"
                    >
                      <span>Continuar al Pago</span>
                      <ArrowRight className="w-5 h-5" aria-hidden="true" />
                    </button>
                  </div>
                </div>
              )}
            </div>
          )}

          {/* PASO 3: MÉTODO DE PAGO DECLARATIVO */}
          {step === 3 && (
            <div className="space-y-6">
              <div>
                <h2 className="text-lg font-bold text-[#0F172A]">
                  3. Selecciona el método de pago
                </h2>
                <p className="text-sm text-[#64748B] mt-1">
                  Elige cómo deseas pagar tu pedido al confirmar la orden.
                </p>
              </div>

              <fieldset className="space-y-3">
                <legend className="sr-only">Método de pago</legend>
                {[
                  {
                    id: 'CONTRAENTREGA' as PaymentMethod,
                    title: 'Pago Contraentrega (Efectivo o Datáfono)',
                    desc: 'Pagas al recibir el pedido en tu dirección. Sin recargos adicionales.',
                    icon: Banknote,
                  },
                  {
                    id: 'TRANSFERENCIA_NEQUI' as PaymentMethod,
                    title: 'Transferencia Nequi / PSE',
                    desc: 'Reserva inmediata de inventario; realiza la transferencia con el código de orden.',
                    icon: Smartphone,
                  },
                  {
                    id: 'TARJETA_CREDITO_DEMO' as PaymentMethod,
                    title: 'Tarjeta Crédito o Débito (Simulación Demo)',
                    desc: 'Aprobación instantánea en estado Pagado para demostración transaccional.',
                    icon: CreditCard,
                  },
                ].map((opt) => {
                  const Icon = opt.icon;
                  const selected = metodoPago === opt.id;
                  return (
                    <label
                      key={opt.id}
                      className={`flex items-start gap-3 sm:gap-4 p-4 rounded-xl border cursor-pointer transition-colors min-h-[48px] ${
                        selected
                          ? 'border-[#5433eb] bg-[#5433eb]/5'
                          : 'border-[#E2E8F0] bg-white hover:bg-[#F8FAFC]'
                      }`}
                    >
                      <input
                        type="radio"
                        name="metodoPago"
                        checked={selected}
                        onChange={() => setMetodoPago(opt.id)}
                        className="mt-1 w-4 h-4 shrink-0 accent-[#5433eb]"
                      />
                      <Icon
                        className={`w-5 h-5 shrink-0 mt-0.5 ${
                          selected ? 'text-[#5433eb]' : 'text-[#64748B]'
                        }`}
                        aria-hidden="true"
                      />
                      <div className="min-w-0">
                        <span className="block text-sm font-bold text-[#0F172A]">
                          {opt.title}
                        </span>
                        <span className="block text-xs text-[#475569] mt-0.5">
                          {opt.desc}
                        </span>
                      </div>
                    </label>
                  );
                })}
              </fieldset>

              <div className="pt-4 flex flex-col-reverse sm:flex-row sm:items-center sm:justify-between gap-3">
                <button
                  type="button"
                  onClick={() => setStep(2)}
                  className="w-full sm:w-auto min-h-[48px] px-6 rounded-xl border border-[#ebebeb] text-sm sm:text-base font-bold text-[#332f2d] hover:bg-[#f2f4f5] transition-all cursor-pointer"
                >
                  Volver
                </button>
                <button
                  type="button"
                  onClick={() => setStep(4)}
                  className="w-full sm:w-auto min-h-[52px] px-6 sm:px-8 rounded-xl bg-[#5433eb] hover:bg-[#4524db] text-white text-base font-bold inline-flex items-center justify-center gap-2.5 shadow-md hover:shadow-lg active:scale-[0.99] transition-all cursor-pointer"
                >
                  <span>Revisar confirmación</span>
                  <ArrowRight className="w-5 h-5" aria-hidden="true" />
                </button>
              </div>
            </div>
          )}

          {/* PASO 4: CONFIRMACIÓN TRANSACCIONAL ACID */}
          {step === 4 && (
            <div className="space-y-6">
              <div>
                <h2 className="text-lg font-bold text-[#0F172A]">
                  4. Confirmar pedido
                </h2>
                <p className="text-sm text-[#64748B] mt-1">
                  Al confirmar, el servidor verificará el stock real en PostgreSQL, descontará las unidades bajo transacción atómica y generará tu comprobante PDF.
                </p>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="p-4 rounded-xl bg-[#F8FAFC] border border-[#E2E8F0]">
                  <span className="text-xs font-semibold text-[#64748B]">
                    Entrega a domicilio
                  </span>
                  <p className="text-sm font-bold text-[#0F172A] mt-1">
                    {user?.nombresCompletos}
                  </p>
                  <p className="text-sm text-[#475569] mt-0.5 break-words">
                    {direccionEntrega}
                  </p>
                  <p className="text-xs text-[#64748B] mt-1">
                    Tel: {telefonoContacto}
                  </p>
                </div>

                <div className="p-4 rounded-xl bg-[#F8FAFC] border border-[#E2E8F0]">
                  <span className="text-xs font-semibold text-[#64748B]">
                    Método de pago elegido
                  </span>
                  <p className="text-sm font-bold text-[#0F172A] mt-1">
                    {PAYMENT_METHOD_LABELS[metodoPago]}
                  </p>
                  <p className="text-xs text-[#065F46] mt-1 font-medium">
                    Precio verificado en base de datos en COP
                  </p>
                </div>
              </div>

              <div className="pt-4 flex flex-col-reverse sm:flex-row sm:items-center sm:justify-between gap-3">
                <button
                  type="button"
                  disabled={submitting}
                  onClick={() => setStep(3)}
                  className="w-full sm:w-auto min-h-[48px] px-6 rounded-xl border border-[#ebebeb] text-sm sm:text-base font-bold text-[#332f2d] hover:bg-[#f2f4f5] transition-all cursor-pointer"
                >
                  Cambiar pago
                </button>
                <button
                  type="button"
                  disabled={submitting}
                  onClick={handleConfirmOrder}
                  className="w-full sm:w-auto min-h-[54px] px-6 sm:px-9 rounded-xl bg-[#5433eb] hover:bg-[#4524db] disabled:opacity-60 text-white text-base font-bold inline-flex items-center justify-center gap-2.5 shadow-lg hover:shadow-xl active:scale-[0.99] transition-all cursor-pointer"
                >
                  {submitting ? (
                    <Loader2 className="w-5 h-5 animate-spin" aria-hidden="true" />
                  ) : (
                    <Lock className="w-5 h-5 shrink-0" aria-hidden="true" />
                  )}
                  <span className="text-center">
                    {submitting
                      ? 'Procesando transacción...'
                      : `Confirmar pedido · ${formatCOP(calculation.total)}`}
                  </span>
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Columna derecha: Resumen financiero */}
        <aside className="lg:col-span-4 bg-white border border-[#E2E8F0] rounded-2xl p-5 sm:p-6 space-y-4 lg:sticky lg:top-24 min-w-0">
          <h2 className="text-base font-bold text-[#0F172A]">
            Resumen de la orden
          </h2>

          <div className="space-y-3 max-h-64 overflow-y-auto pr-1">
            {calculation.items.map((item) => (
              <div
                key={item.productoId}
                className="flex items-start justify-between gap-3 text-sm"
              >
                <div className="min-w-0">
                  <p className="font-medium text-[#0F172A] truncate">
                    {item.nombre}
                  </p>
                  <p className="text-xs text-[#64748B] tabular-nums">
                    {item.cantidadSolicitada} × {formatCOP(item.precioUnitario, false)}
                  </p>
                </div>
                <span className="font-semibold text-[#0F172A] tabular-nums shrink-0">
                  {formatCOP(item.subtotalLinea, false)}
                </span>
              </div>
            ))}
          </div>

          <div className="pt-4 border-t border-[#E2E8F0] space-y-2 text-sm">
            <div className="flex justify-between text-[#475569]">
              <span>Subtotal</span>
              <span className="tabular-nums font-medium text-[#0F172A]">
                {formatCOP(calculation.subtotal)}
              </span>
            </div>
            <div className="flex justify-between text-[#475569]">
              <span>Envío</span>
              <span className="tabular-nums font-medium text-[#0F172A]">
                {calculation.costoEnvio === 0
                  ? 'Gratis'
                  : formatCOP(calculation.costoEnvio)}
              </span>
            </div>
            <div className="pt-3 border-t border-[#E2E8F0] flex justify-between items-baseline">
              <span className="font-bold text-[#0F172A]">Total a pagar</span>
              <span className="text-xl font-extrabold text-[#0F172A] tabular-nums">
                {formatCOP(calculation.total)}
              </span>
            </div>
          </div>
        </aside>
      </div>
    </main>
  );
}
