import { useAuth } from "@/lib/auth/AuthContext";

export function TopBar() {
  const { profile } = useAuth();
  const firstName = profile?.displayName?.split(" ")[0] ?? "Rider";

  return (
    <header className="sticky top-0 z-30 flex h-14 items-center justify-between border-b border-border bg-obsidian/85 px-4 backdrop-blur-md lg:hidden">
      <span className="font-display text-base tracking-[0.06em] text-ivory">TRIPMETER</span>
      <span className="text-sm text-stone">Hi, {firstName}</span>
    </header>
  );
}
