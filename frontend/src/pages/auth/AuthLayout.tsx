import type { ReactNode } from "react";
import { ImageSlot } from "@/components/ui/ImageSlot";

export function AuthLayout({ children, tagline }: { children: ReactNode; tagline: string }) {
  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      <div className="relative hidden lg:block">
        <ImageSlot
          category="hero"
          file="auth-rider-sunrise.png"
          alt="A helmeted rider beside their motorcycle on an early morning city road"
          className="absolute inset-0 h-full w-full"
          fallbackLabel="Earthy Explorer"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-obsidian via-obsidian/10 to-transparent" />
        <div className="absolute inset-x-0 bottom-0 p-12">
          <p className="font-display text-4xl leading-[1.1] text-ivory text-balance">
            Your ride.
            <br />
            Your machine.
            <br />
            Your money.
          </p>
          <p className="mt-4 max-w-sm text-sm text-sand/80">{tagline}</p>
        </div>
      </div>

      <div className="flex items-center justify-center px-6 py-12">
        <div className="w-full max-w-sm">
          <div className="mb-10 lg:hidden">
            <span className="font-display text-2xl tracking-[0.06em] text-ivory">TRIPMETER</span>
          </div>
          {children}
        </div>
      </div>
    </div>
  );
}
