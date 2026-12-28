import { Outlet } from "react-router-dom";
import { Sidebar } from "./Sidebar";
import { TopBar } from "./TopBar";
import { OfflineSyncStatus } from "./OfflineSyncStatus";
import { BottomNav } from "./BottomNav";
import { useLenis } from "@/lib/hooks/useLenis";

export function AppShell() {
  useLenis();

  return (
    <div className="flex min-h-screen bg-obsidian">
      <Sidebar />
      <div className="flex min-w-0 flex-1 flex-col lg:pl-64">
        <TopBar />
        <OfflineSyncStatus />
        <main className="flex-1 pb-20 lg:pb-0">
          <Outlet />
        </main>
        <BottomNav />
      </div>
    </div>
  );
}
