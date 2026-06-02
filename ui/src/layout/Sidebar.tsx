import React from "react";

interface SidebarProps {
  children: React.ReactNode;
}

const Sidebar: React.FC<SidebarProps> = ({ children }) => {
  return (
    <div
      className="h-full bg-white"
      style={{
        width: "340px",
      }}
    >
      {children}
    </div>
  );
};

export default Sidebar;
