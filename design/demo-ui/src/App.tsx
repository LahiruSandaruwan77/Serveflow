import { useState, type ReactNode } from "react";

const nav = [
  ["00", "Cover & overview"],
  ["01", "Foundations"],
  ["02", "Component library"],
  ["03", "Authentication"],
  ["04", "Owner & manager"],
  ["05", "Point of sale"],
  ["06", "Kitchen display"],
  ["07", "Customer ordering"],
  ["08", "Platform admin"],
  ["09", "Dialogs & states"],
  ["10", "Responsive"],
  ["11", "Flows & prototypes"],
  ["12", "Developer handoff"],
];

const iconPaths: Record<string, ReactNode> = {
  grid: (
    <>
      <rect x="3" y="3" width="7" height="7" rx="1" />
      <rect x="14" y="3" width="7" height="7" rx="1" />
      <rect x="3" y="14" width="7" height="7" rx="1" />
      <rect x="14" y="14" width="7" height="7" rx="1" />
    </>
  ),
  layers: (
    <>
      <path d="m12 2 9 5-9 5-9-5 9-5Z" />
      <path d="m3 12 9 5 9-5M3 17l9 5 9-5" />
    </>
  ),
  store: (
    <>
      <path d="M3 9h18l-2-6H5L3 9ZM5 9v12h14V9M9 21v-7h6v7" />
      <path d="M3 9a3 3 0 0 0 6 0 3 3 0 0 0 6 0 3 3 0 0 0 6 0" />
    </>
  ),
  user: (
    <>
      <circle cx="12" cy="8" r="4" />
      <path d="M4 21a8 8 0 0 1 16 0" />
    </>
  ),
  lock: (
    <>
      <rect x="4" y="10" width="16" height="11" rx="2" />
      <path d="M8 10V7a4 4 0 0 1 8 0v3" />
    </>
  ),
  monitor: (
    <>
      <rect x="2" y="3" width="20" height="14" rx="2" />
      <path d="M8 21h8M12 17v4" />
    </>
  ),
  chef: (
    <>
      <path d="M6 10a4 4 0 0 1 2-7 4 4 0 0 1 7 0 4 4 0 0 1 3 7v5H6v-5ZM6 15v5h12v-5" />
    </>
  ),
  phone: <rect x="7" y="2" width="10" height="20" rx="2" />,
  shield: (
    <>
      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10Z" />
      <path d="m9 12 2 2 4-4" />
    </>
  ),
  bell: (
    <>
      <path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4" />
    </>
  ),
  route: (
    <>
      <circle cx="6" cy="19" r="3" />
      <circle cx="18" cy="5" r="3" />
      <path d="M6 16V8a3 3 0 0 1 3-3h6M18 8v6a3 3 0 0 1-3 3H9" />
    </>
  ),
  code: <path d="m8 9-4 3 4 3M16 9l4 3-4 3M14 5l-4 14" />,
  search: (
    <>
      <circle cx="11" cy="11" r="7" />
      <path d="m20 20-4-4" />
    </>
  ),
  plus: <path d="M12 5v14M5 12h14" />,
  check: <path d="m5 12 4 4L19 6" />,
  arrow: <path d="M5 12h14m-5-5 5 5-5 5" />,
  clock: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" />
    </>
  ),
  wifi: (
    <>
      <path d="M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0" />
      <circle cx="12" cy="19" r="1" />
    </>
  ),
  cart: (
    <>
      <path d="M3 3h2l2.4 11h10.8l2-7H6" />
      <circle cx="9" cy="19" r="1.5" />
      <circle cx="17" cy="19" r="1.5" />
    </>
  ),
  alert: (
    <>
      <path d="M12 3 2.5 20h19L12 3Z" />
      <path d="M12 9v5M12 17h.01" />
    </>
  ),
  receipt: (
    <>
      <path d="M5 3v18l3-2 4 2 4-2 3 2V3l-3 2-4-2-4 2-3-2Z" />
      <path d="M9 9h6M9 13h6" />
    </>
  ),
};

function Icon({ n, s = 18 }: { n: string; s?: number }) {
  return (
    <svg
      width={s}
      height={s}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      {iconPaths[n] || iconPaths.grid}
    </svg>
  );
}
function Logo({ dark = false }: { dark?: boolean }) {
  return (
    <div className={`logo ${dark ? "dark" : ""}`}>
      <i>
        <b />
        <b />
        <b />
      </i>
      <strong>serveflow</strong>
    </div>
  );
}
function Badge({ children, t = "neutral" }: { children: ReactNode; t?: string }) {
  return <span className={`badge ${t}`}>{children}</span>;
}
function Btn({
  children,
  t = "primary",
  icon,
}: {
  children: ReactNode;
  t?: string;
  icon?: string;
}) {
  return (
    <button className={`btn ${t}`}>
      {icon && <Icon n={icon} s={16} />} {children}
    </button>
  );
}
function Title({
  num,
  title,
  text,
  side,
}: {
  num: string;
  title: string;
  text: string;
  side?: ReactNode;
}) {
  return (
    <div className="title">
      <div>
        <span>{num}</span>
        <h1>{title}</h1>
        <p>{text}</p>
      </div>
      {side}
    </div>
  );
}

function Cover() {
  return (
    <div className="cover">
      <section className="hero">
        <div className="hero-copy">
          <Badge t="blue">UI system · MVP v1.1</Badge>
          <h1>
            One clear flow,
            <br />
            <em>from order to service.</em>
          </h1>
          <p>
            A complete design language for the multi-tenant restaurant operating system—built for
            owners, counter staff, kitchens, and guests.
          </p>
          <div>
            <Btn icon="arrow">Explore the system</Btn>
            <Btn t="light">View inventory</Btn>
          </div>
        </div>
        <div className="hero-visual">
          <div className="mock-app">
            <header>
              <Logo />
              <span>AN</span>
            </header>
            <div>
              <aside />
              <main>
                <h3>Today at Colombo</h3>
                <section>
                  <b>
                    148<small>Orders</small>
                  </b>
                  <b>
                    LKR 251k<small>Net sales</small>
                  </b>
                  <b>
                    18<small>Open</small>
                  </b>
                </section>
                <article>
                  {[38, 55, 43, 71, 63, 88, 72, 96].map((h, i) => (
                    <i key={i} style={{ height: `${h}%` }} />
                  ))}
                </article>
              </main>
            </div>
          </div>
          <div className="ready-toast">
            <i>
              <Icon n="check" />
            </i>
            <span>
              <small>ORDER READY</small>
              <b>#261115-042</b>
              <em>Table 08 · 3 items</em>
            </span>
          </div>
        </div>
      </section>
      <section className="principle">
        <div>
          <small>DESIGN PRINCIPLE</small>
          <h2>Operational clarity over decorative complexity.</h2>
          <p>
            Every surface emphasizes the next permitted action, preserves tenant and branch context,
            and stays legible during fast service.
          </p>
        </div>
        <div className="numbers">
          {[
            ["6", "role experiences"],
            ["96", "requirements"],
            ["13", "design pages"],
            ["46", "dialog patterns"],
          ].map((x) => (
            <span key={x[1]}>
              <b>{x[0]}</b>
              <small>{x[1]}</small>
            </span>
          ))}
        </div>
      </section>
      <section className="roles">
        {[
          ["shield", "SUPER ADMIN", "Platform control"],
          ["store", "OWNER", "Business oversight"],
          ["layers", "MANAGER", "Branch operations"],
          ["monitor", "CASHIER", "Fast order flow"],
          ["chef", "KITCHEN", "Preparation board"],
          ["phone", "CUSTOMER", "Mobile ordering"],
        ].map((x) => (
          <div key={x[1]}>
            <i>
              <Icon n={x[0]} />
            </i>
            <span>
              <b>{x[1]}</b>
              <small>{x[2]}</small>
            </span>
          </div>
        ))}
      </section>
    </div>
  );
}

function Foundations() {
  const colors = [
    ["Primary", "#2563EB"],
    ["Ink", "#0F172A"],
    ["Muted", "#64748B"],
    ["Canvas", "#F8FAFC"],
    ["Success", "#16A34A"],
    ["Warning", "#D97706"],
    ["Error", "#DC2626"],
    ["Info", "#0284C7"],
  ];
  return (
    <Page>
      <Title
        num="01"
        title="Foundations"
        text="Semantic primitives shared by every Serveflow experience."
        side={<Badge t="green">AA contrast reviewed</Badge>}
      />
      <Panel title="Color tokens">
        <div className="swatches">
          {colors.map((x) => (
            <div key={x[0]}>
              <i style={{ background: x[1] }} />
              <b>{x[0]}</b>
              <code>{x[1]}</code>
            </div>
          ))}
        </div>
      </Panel>
      <div className="two">
        <Panel title="Typography · Inter">
          <div className="types">
            <span>
              <small>DISPLAY · 32/40</small>
              <b>Serve every table.</b>
            </span>
            <span>
              <small>PAGE · 28/36</small>
              <b>Today at Colombo</b>
            </span>
            <span>
              <small>BODY · 15/22</small>
              <b>Clear language for busy restaurant teams.</b>
            </span>
          </div>
        </Panel>
        <Panel title="Spacing & shape">
          <div className="spacing">
            {[4, 8, 12, 16, 24, 32, 40, 48].map((n) => (
              <span key={n}>
                <b>{n}</b>
                <i style={{ width: n * 2 }} />
              </span>
            ))}
          </div>
          <p className="note">
            8px base grid · 8px controls · 12px cards · full-radius status labels
          </p>
        </Panel>
      </div>
      <Panel title="Status semantics">
        <div className="badges">
          <Badge t="blue">New</Badge>
          <Badge t="indigo">Accepted</Badge>
          <Badge t="amber">Preparing</Badge>
          <Badge t="green">Ready</Badge>
          <Badge t="emerald">Completed</Badge>
          <Badge t="red">Cancelled</Badge>
          <hr />
          <Badge t="red">Unpaid</Badge>
          <Badge t="amber">Partially paid</Badge>
          <Badge t="green">Paid</Badge>
          <Badge t="purple">Refunded</Badge>
        </div>
        <p className="note">Color is always reinforced with a label and, where useful, an icon.</p>
      </Panel>
    </Page>
  );
}

function Components() {
  return (
    <Page>
      <Title
        num="02"
        title="Component library"
        text="Reusable families with documented variants and operational touch targets."
        side={<span className="meta">38 families · 164 variants</span>}
      />
      <div className="component-grid">
        <Panel title="Button family" wide>
          <div className="button-row">
            <Btn>Primary</Btn>
            <Btn t="dark">Secondary</Btn>
            <Btn t="outline">Outline</Btn>
            <Btn t="ghost">Ghost</Btn>
            <Btn t="danger">Destructive</Btn>
            <button className="btn" disabled>
              Disabled
            </button>
          </div>
          <code className="spec">
            Button / [Variant] / [SM|MD|LG] / [Default|Hover|Focus|Pressed|Loading|Disabled]
          </code>
        </Panel>
        <Panel title="Text inputs">
          <label className="field">
            Email address *<span>name@restaurant.lk</span>
            <small>Use your work email address.</small>
          </label>
          <label className="field error">
            Branch code
            <span>
              COL 01 <Icon n="alert" s={15} />
            </span>
            <small>Use letters, numbers, and hyphens only.</small>
          </label>
        </Panel>
        <Panel title="Selectors">
          <div className="select">
            <Icon n="store" />
            <span>Burger House — Colombo</span>
            <b>⌄</b>
          </div>
          <div className="segments">
            <button className="on">Dine in</button>
            <button>Takeaway</button>
            <button>Pickup</button>
          </div>
          <label className="switch">
            <i>
              <Icon n="check" s={13} />
            </i>
            QR ordering enabled
            <em />
          </label>
        </Panel>
        <Panel title="Feedback">
          <div className="toast">
            <i>
              <Icon n="check" />
            </i>
            <span>
              <b>Payment recorded</b>
              <small>LKR 2,500.00 added to order #042.</small>
            </span>
          </div>
          <div className="toast warn">
            <i>
              <Icon n="wifi" />
            </i>
            <span>
              <b>Connection interrupted</b>
              <small>Live updates unavailable. Reconnecting…</small>
            </span>
          </div>
        </Panel>
        <Panel title="Data table" wide>
          <SimpleTable />
        </Panel>
      </div>
    </Page>
  );
}

function SimpleTable() {
  return (
    <div className="table">
      <header>
        <span>Order</span>
        <span>Type</span>
        <span>Status</span>
        <span>Payment</span>
        <span>Total</span>
      </header>
      {[
        ["261115-042", "Dine in", "Ready", "Unpaid", "LKR 4,433.00"],
        ["261115-041", "Takeaway", "Preparing", "Paid", "LKR 2,650.00"],
        ["261115-040", "Dine in", "Completed", "Paid", "LKR 6,200.00"],
      ].map((r, i) => (
        <div key={r[0]}>
          {r.map((x, j) => (
            <span key={x}>
              {j === 2 ? (
                <Badge t={i === 0 ? "green" : i === 1 ? "amber" : "emerald"}>{x}</Badge>
              ) : j === 3 ? (
                <Badge t={i === 0 ? "red" : "green"}>{x}</Badge>
              ) : (
                x
              )}
            </span>
          ))}
        </div>
      ))}
    </div>
  );
}

function Auth() {
  return (
    <Page>
      <Title
        num="03"
        title="Authentication & onboarding"
        text="A focused path from account creation to first service, including tenant switching and invitation recovery."
      />
      <div className="auth-grid">
        <div className="auth-card login">
          <Logo />
          <div>
            <Badge t="blue">AUTH-01</Badge>
            <h2>Welcome back</h2>
            <p>Sign in to continue to Serveflow.</p>
            <label>
              Email address<span>anika@foodhub.lk</span>
            </label>
            <label>
              Password<span>••••••••••••</span>
            </label>
            <Btn>Sign in</Btn>
            <small>
              New to Serveflow? <b>Create a business account</b>
            </small>
          </div>
        </div>
        <div className="auth-card setup">
          <div className="stepper">
            <b>✓</b>
            <i />
            <b>2</b>
            <i />
            <b>3</b>
          </div>
          <Badge t="blue">AUTH-04</Badge>
          <h2>Set up your first branch</h2>
          <p>Configure the location customers will order from.</p>
          <div className="form">
            <label>
              Branch name<span>Colombo</span>
            </label>
            <label>
              Branch code<span>BHC-CMB</span>
            </label>
            <label className="full">
              Address<span>42 Galle Road, Colombo 03</span>
            </label>
            <label>
              Tax rate<span>18.00%</span>
            </label>
            <label>
              Service charge<span>10.00%</span>
            </label>
          </div>
          <div className="end">
            <Btn t="ghost">Back</Btn>
            <Btn>Continue</Btn>
          </div>
        </div>
        <div className="auth-card tenants">
          <Badge t="blue">AUTH-06</Badge>
          <h2>Choose a workspace</h2>
          <p>Your role and permissions change by business.</p>
          {[
            ["FG", "FoodHub Group", "Owner · 3 branches"],
            ["HC", "Harbour Café", "Manager · 1 branch"],
          ].map((x, i) => (
            <button className={i ? "" : "chosen"} key={x[0]}>
              <i>{x[0]}</i>
              <span>
                <b>{x[1]}</b>
                <small>{x[2]}</small>
              </span>
              <Icon n="arrow" />
            </button>
          ))}
        </div>
      </div>
      <Index
        items={[
          "Login",
          "Business registration",
          "Restaurant setup",
          "Branch setup",
          "Completion",
          "Tenant selection",
          "Invitation acceptance",
          "Change password",
          "Expired invitation",
          "Session expired",
        ]}
      />
    </Page>
  );
}

function Shell({ children, active = "Dashboard" }: { children: ReactNode; active?: string }) {
  const items = [
    "Dashboard",
    "Point of Sale",
    "Orders",
    "Payments",
    "Restaurants",
    "Branches",
    "Menu management",
    "Tables & QR",
    "Staff",
    "Reports",
    "Audit logs",
  ];
  return (
    <div className="shell">
      <aside>
        <Logo />
        <div className="workspace">
          <i>FG</i>
          <span>
            <small>WORKSPACE</small>
            <b>FoodHub Group</b>
          </span>
          ⌄
        </div>
        <nav>
          {items.map((x, i) => (
            <button className={x === active ? "on" : ""} key={x}>
              <Icon
                n={
                  [
                    "grid",
                    "monitor",
                    "receipt",
                    "receipt",
                    "store",
                    "store",
                    "layers",
                    "grid",
                    "user",
                    "layers",
                    "shield",
                  ][i]
                }
                s={15}
              />
              {x}
              {x === "Orders" && <b>8</b>}
            </button>
          ))}
        </nav>
        <div className="profile">
          <i>AN</i>
          <span>
            <b>Anika Perera</b>
            <small>OWNER</small>
          </span>
        </div>
      </aside>
      <main>
        <header>
          <span>FoodHub Group　/　All branches</span>
          <div>
            <Badge t="green">
              <Icon n="wifi" s={12} /> Live
            </Badge>
            <span>
              Business date
              <br />
              <b>15 Nov 2026</b>
            </span>
          </div>
        </header>
        {children}
      </main>
    </div>
  );
}

function Dashboard() {
  const k = [
    ["Orders today", "148", "+12.4%"],
    ["Gross sales", "LKR 286,450", "+8.2%"],
    ["Net sales", "LKR 251,320", "+9.6%"],
    ["Open orders", "18", "5 new"],
    ["Average order", "LKR 1,935", "+3.1%"],
    ["Unpaid completed", "6", "Review"],
  ];
  return (
    <Page wide>
      <Title
        num="04"
        title="Owner & manager workspace"
        text="Context-aware business setup, live operations, and reporting."
        side={<Badge t="indigo">Desktop · 1440</Badge>}
      />
      <Frame label="DASH-01 · OWNER · ALL BRANCHES">
        <Shell>
          <div className="dashboard">
            <div className="dash-head">
              <span>
                <small>Sunday, 15 November</small>
                <h2>Good morning, Anika</h2>
                <p>Here’s how FoodHub Group is performing today.</p>
              </span>
              <div>
                <Btn t="outline">View orders</Btn>
                <Btn icon="plus">New POS order</Btn>
              </div>
            </div>
            <div className="kpis">
              {k.map((x, i) => (
                <div className={i === 5 ? "attention" : ""} key={x[0]}>
                  <span>{x[0]}</span>
                  <b>{x[1]}</b>
                  <small>{x[2]}</small>
                </div>
              ))}
            </div>
            <div className="dash-content">
              <Panel title="Net sales · All branches">
                <div className="chart">
                  {[40, 58, 45, 66, 72, 61, 86, 74, 92, 70, 84, 100].map((h, i) => (
                    <i className={i === 11 ? "active" : ""} key={i} style={{ height: `${h}%` }} />
                  ))}
                </div>
              </Panel>
              <Panel title="Open orders">
                <div className="donut">
                  <i />
                  <span>
                    <b>18</b>
                    <small>active orders</small>
                  </span>
                </div>
                <div className="legend">
                  <span>
                    ● Accepted <b>7</b>
                  </span>
                  <span>
                    ● Preparing <b>8</b>
                  </span>
                  <span>
                    ● Ready <b>3</b>
                  </span>
                </div>
              </Panel>
              <Panel title="Recent orders" wide>
                <SimpleTable />
              </Panel>
            </div>
          </div>
        </Shell>
      </Frame>
      <MenuManagement />
      <Index
        items={[
          "Restaurant directory",
          "Branch details",
          "Tenant settings",
          "Staff directory",
          "Invite staff",
          "Invitation management",
          "Menu overview",
          "Branch pricing",
          "Tables & QR",
          "Reports",
          "Audit logs",
        ]}
      />
    </Page>
  );
}

function MenuManagement() {
  const menuRows = [
    ["CB", "Classic Chicken Burger", "Burgers", "LKR 1,250.00", "Size, Extras", "Active"],
    ["DB", "Double Beef Burger", "Burgers", "LKR 1,850.00", "Size, Extras", "Active"],
    ["MP", "Margherita Pizza", "Pizza", "LKR 2,200.00", "Size, Toppings", "Active"],
    ["FR", "Chicken Fried Rice", "Rice & Meals", "LKR 1,450.00", "Extras", "Active"],
    ["BR", "Chocolate Brownie", "Desserts", "LKR 850.00", "—", "Inactive"],
  ];
  return (
    <section className="menu-module">
      <div className="module-heading">
        <div>
          <span>Next mandatory MVP module</span>
          <h2>Menu management</h2>
          <p>
            Restaurant-owned categories, items, and modifiers with explicit branch-level price and
            availability overrides.
          </p>
        </div>
        <div>
          <Badge t="green">FR-020–026</Badge>
          <Badge t="blue">FR-076–079</Badge>
          <Badge>OWNER · MANAGER</Badge>
        </div>
      </div>

      <Frame label="MENU-01 · MENU OVERVIEW · BURGER HOUSE">
        <Shell active="Menu management">
          <div className="menu-admin">
            <div className="menu-admin-head">
              <div>
                <span className="breadcrumb">Restaurant Management / Menu</span>
                <h2>Menu management</h2>
                <p>Manage Burger House categories, items, and modifier assignments.</p>
              </div>
              <div>
                <Btn t="outline" icon="plus">
                  Add category
                </Btn>
                <Btn icon="plus">Add menu item</Btn>
              </div>
            </div>
            <div className="menu-context">
              <button>
                <i>BH</i>
                <span>
                  <small>RESTAURANT</small>
                  <b>Burger House</b>
                </span>
                ⌄
              </button>
              <div className="menu-tabs">
                <button className="on">Menu items</button>
                <button>Categories</button>
                <button>Modifier groups</button>
                <button>Branch configuration</button>
              </div>
            </div>
            <div className="menu-workspace">
              <aside>
                <header>
                  <b>Categories</b>
                  <button>
                    <Icon n="plus" s={14} />
                  </button>
                </header>
                {[
                  ["All items", "24"],
                  ["Burgers", "6"],
                  ["Pizza", "5"],
                  ["Rice & Meals", "4"],
                  ["Beverages", "6"],
                  ["Desserts", "3"],
                ].map((category, index) => (
                  <button className={index === 0 ? "on" : ""} key={category[0]}>
                    <span>{category[0]}</span>
                    <small>{category[1]}</small>
                  </button>
                ))}
                <div className="category-note">
                  <Icon n="layers" s={15} />
                  <span>Drag categories in the Categories tab to control public menu order.</span>
                </div>
              </aside>
              <main>
                <div className="menu-toolbar">
                  <div className="menu-search">
                    <Icon n="search" s={15} />
                    <span>Search menu items</span>
                  </div>
                  <button>Status: All　⌄</button>
                  <button>Sort: Display order　⌄</button>
                  <span>24 items</span>
                </div>
                <div className="menu-table">
                  <header>
                    <span>Item</span>
                    <span>Category</span>
                    <span>Base price</span>
                    <span>Modifier groups</span>
                    <span>Status</span>
                    <span />
                  </header>
                  {menuRows.map((row, index) => (
                    <div key={row[1]}>
                      <span>
                        <i className={`menu-thumb f${index}`}>{row[0]}</i>
                        <b>
                          {row[1]}
                          <small>
                            {index === 0
                              ? "Crispy chicken, house slaw and signature sauce."
                              : "Available at 3 branches"}
                          </small>
                        </b>
                      </span>
                      <span>{row[2]}</span>
                      <span>
                        <b>{row[3]}</b>
                      </span>
                      <span>{row[4]}</span>
                      <span>
                        <Badge t={row[5] === "Active" ? "green" : "neutral"}>{row[5]}</Badge>
                      </span>
                      <button aria-label={`Actions for ${row[1]}`}>•••</button>
                    </div>
                  ))}
                </div>
                <div className="menu-pagination">
                  <span>Showing 1–5 of 24 items</span>
                  <div>
                    <button disabled>‹</button>
                    <button className="on">1</button>
                    <button>2</button>
                    <button>3</button>
                    <button>›</button>
                  </div>
                </div>
              </main>
            </div>
          </div>
        </Shell>
      </Frame>

      <div className="menu-detail-grid">
        <section className="menu-form-preview">
          <header>
            <span>
              <small>MENU-03 · FORM DRAWER</small>
              <b>Create menu item</b>
            </span>
            <button>×</button>
          </header>
          <div className="menu-form-body">
            <div className="upload-box">
              <i>CB</i>
              <span>
                <b>Item image</b>
                <small>PNG or JPG · 4 MB maximum</small>
              </span>
              <Btn t="outline">Replace</Btn>
            </div>
            <div className="form-fields">
              <label className="field">
                Item name *<span>Classic Chicken Burger</span>
              </label>
              <label className="field">
                Category *<span>Burgers　⌄</span>
              </label>
              <label className="field full-field">
                Description
                <span className="textarea-field">
                  Crispy chicken, house slaw, pickles and signature pepper sauce.
                </span>
              </label>
              <label className="field">
                Base price *<span>LKR　1,250.00</span>
              </label>
              <label className="field">
                Display order
                <span>1</span>
              </label>
            </div>
            <div className="modifier-picker">
              <div>
                <b>Modifier groups</b>
                <small>Groups inherit their own minimum and maximum rules.</small>
              </div>
              <label>
                <i>✓</i>
                <span>
                  <b>Size</b>
                  <small>Required · Choose exactly 1</small>
                </span>
                <em>≡</em>
              </label>
              <label>
                <i>✓</i>
                <span>
                  <b>Extras</b>
                  <small>Optional · Choose up to 2</small>
                </span>
                <em>≡</em>
              </label>
              <button>+ Attach modifier group</button>
            </div>
          </div>
          <footer>
            <span>
              Active item <em>Visible on configured branch menus</em>
            </span>
            <div>
              <Btn t="ghost">Cancel</Btn>
              <Btn>Save menu item</Btn>
            </div>
          </footer>
        </section>

        <section className="modifier-preview">
          <header>
            <span>
              <small>MENU-06 · MODIFIER GROUP</small>
              <b>Size</b>
            </span>
            <Badge t="green">Active</Badge>
          </header>
          <div className="selection-rule">
            <span>
              <small>MINIMUM</small>
              <b>1</b>
            </span>
            <Icon n="arrow" s={16} />
            <span>
              <small>MAXIMUM</small>
              <b>1</b>
            </span>
            <Badge t="blue">Required · single select</Badge>
          </div>
          <div className="option-list">
            <div className="option-head">
              <b>Options</b>
              <button>+ Add option</button>
            </div>
            {[
              ["Regular", "LKR 0.00", "Active"],
              ["Large", "+ LKR 250.00", "Active"],
              ["Family", "+ LKR 650.00", "Inactive"],
            ].map((option) => (
              <div key={option[0]}>
                <i>≡</i>
                <span>
                  <b>{option[0]}</b>
                  <small>{option[1]}</small>
                </span>
                <Badge t={option[2] === "Active" ? "green" : "neutral"}>{option[2]}</Badge>
                <button>•••</button>
              </div>
            ))}
          </div>
          <div className="modifier-usage">
            <Icon n="layers" s={16} />
            <span>
              <b>Attached to 8 menu items</b>
              <small>Changing selection rules affects new orders only.</small>
            </span>
          </div>
        </section>
      </div>

      <Frame label="MENU-08 · BRANCH MENU CONFIGURATION · COLOMBO">
        <div className="branch-config">
          <header>
            <div>
              <small>BRANCH-SPECIFIC OVERRIDES</small>
              <h3>Burger House — Colombo</h3>
              <p>Base menu values remain unchanged. Overrides apply only at this branch.</p>
            </div>
            <div>
              <div className="menu-search">
                <Icon n="search" s={15} />
                <span>Search items</span>
              </div>
              <button>Availability: All　⌄</button>
            </div>
          </header>
          <div className="branch-table">
            <header>
              <span>Menu item</span>
              <span>Base price</span>
              <span>Branch override</span>
              <span>Effective price</span>
              <span>Availability</span>
              <span />
            </header>
            {[
              ["Classic Chicken Burger", "LKR 1,250.00", "—", "LKR 1,250.00", true],
              ["Double Beef Burger", "LKR 1,850.00", "LKR 1,950.00", "LKR 1,950.00", true],
              ["Margherita Pizza", "LKR 2,200.00", "—", "LKR 2,200.00", false],
              ["Chicken Fried Rice", "LKR 1,450.00", "LKR 1,500.00", "LKR 1,500.00", true],
            ].map((row, index) => (
              <div key={row[0] as string}>
                <span>
                  <i className={`mini-food f${index}`}>{(row[0] as string).slice(0, 2)}</i>
                  <b>{row[0] as string}</b>
                </span>
                <span>{row[1] as string}</span>
                <span className={row[2] !== "—" ? "override-value" : ""}>
                  {row[2] as string}
                  {row[2] !== "—" && <small>Override</small>}
                </span>
                <span>
                  <b>{row[3] as string}</b>
                </span>
                <span>
                  <i className={`toggle ${row[4] ? "on" : ""}`} />
                  <b>{row[4] ? "Available" : "Sold out"}</b>
                </span>
                <button>•••</button>
              </div>
            ))}
          </div>
          <footer>
            <Icon n="shield" s={16} />
            Cashier and kitchen roles can change availability only. Price overrides remain
            restricted to OWNER and authorized MANAGER users.
          </footer>
        </div>
      </Frame>

      <div className="menu-states">
        <div className="menu-empty">
          <i>
            <Icon n="layers" />
          </i>
          <b>No menu items yet</b>
          <p>Create a category first, then add your first item.</p>
          <Btn icon="plus">Add menu item</Btn>
        </div>
        <div className="menu-loading">
          <span />
          <i />
          <i />
          <i />
          <i />
        </div>
        <div className="menu-error">
          <i>
            <Icon n="alert" />
          </i>
          <span>
            <b>Menu changes could not be saved</b>
            <p>Your entries are still here. Check your connection and try again.</p>
          </span>
          <Btn t="outline">Try again</Btn>
        </div>
        <div className="soldout-dialog">
          <Badge t="amber">Confirmation</Badge>
          <h3>Mark Margherita Pizza as sold out?</h3>
          <p>Customers and POS staff at Colombo will no longer be able to add this item.</p>
          <div>
            <Btn t="ghost">Cancel</Btn>
            <Btn t="danger">Mark sold out</Btn>
          </div>
        </div>
      </div>
      <div className="module-notes">
        <span>
          <b>Ownership</b> Categories, items, and modifier groups belong to the selected restaurant.
        </span>
        <span>
          <b>Branch inheritance</b> No override means available at the restaurant base price.
        </span>
        <span>
          <b>Historical accuracy</b> Editing a menu item never changes submitted order snapshots.
        </span>
        <span>
          <b>Validation</b> Required groups must satisfy minimum and maximum selection counts.
        </span>
      </div>
    </section>
  );
}

const products = [
  ["CB", "Classic Chicken Burger", "LKR 1,250"],
  ["DB", "Double Beef Burger", "LKR 1,850"],
  ["MP", "Margherita Pizza", "LKR 2,200"],
  ["FR", "Chicken Fried Rice", "LKR 1,450"],
  ["IC", "Iced Coffee", "LKR 650"],
  ["BR", "Chocolate Brownie", "Sold out"],
];
function POS() {
  return (
    <Page wide>
      <Title
        num="05"
        title="Point of sale"
        text="One-screen ordering with persistent totals and touch-friendly controls."
        side={<span className="meta">Primary · Cashier</span>}
      />
      <Frame label="POS-01 · BURGER HOUSE — COLOMBO">
        <div className="pos">
          <header>
            <Logo />
            <div className="branch">
              <i>BH</i>
              <span>
                <small>BRANCH</small>
                <b>Burger House — Colombo</b>
              </span>
              ⌄
            </div>
            <Badge t="green">
              <Icon n="wifi" s={12} /> Connected
            </Badge>
            <i className="avatar">NP</i>
          </header>
          <main>
            <section>
              <div className="pos-head">
                <span>
                  <h2>New order</h2>
                  <small>Sunday, 15 Nov · 12:48 PM</small>
                </span>
                <div className="search">
                  <Icon n="search" /> Search menu items　⌘K
                </div>
              </div>
              <div className="categories">
                {["All items", "Burgers", "Pizza", "Rice & Meals", "Beverages", "Desserts"].map(
                  (x, i) => (
                    <button className={i ? "" : "on"} key={x}>
                      {x}
                    </button>
                  ),
                )}
              </div>
              <div className="products">
                {products.map((x, i) => (
                  <button className={i === 5 ? "sold" : ""} key={x[0]}>
                    <i className={`food f${i}`}>
                      {x[0]}
                      {i === 5 && <em>Sold out</em>}
                    </i>
                    <b>{x[1]}</b>
                    <span>{x[2]}</span>
                    {i < 5 && (
                      <small>
                        <Icon n="plus" s={15} />
                      </small>
                    )}
                  </button>
                ))}
              </div>
            </section>
            <aside>
              <div className="cart-title">
                <h3>Current order</h3>
                <Badge>3 items</Badge>
              </div>
              <div className="segments">
                <button className="on">Dine in</button>
                <button>Takeaway</button>
                <button>Pickup</button>
              </div>
              <button className="table-select">
                <Icon n="grid" /> Table 08 <small>2 active orders</small>⌄
              </button>
              <div className="cart-lines">
                <div>
                  <i>2</i>
                  <span>
                    <b>Classic Chicken Burger</b>
                    <small>Large · Extra cheese</small>
                  </span>
                  <b>LKR 3,400.00</b>
                </div>
                <div>
                  <i>1</i>
                  <span>
                    <b>Iced Coffee</b>
                    <small>Regular · No ice</small>
                  </span>
                  <b>LKR 650.00</b>
                </div>
              </div>
              <button className="discount">
                + Add discount <small>Manager approval</small>
              </button>
              <div className="totals">
                <span>
                  Subtotal <b>LKR 4,050.00</b>
                </span>
                <span>
                  Service charge · 10% <b>LKR 405.00</b>
                </span>
                <span>
                  Tax · 18% <b>LKR 801.90</b>
                </span>
                <strong>
                  Total <b>LKR 5,256.90</b>
                </strong>
              </div>
              <button className="place">
                <span>Place order</span>
                <b>LKR 5,256.90</b>
              </button>
            </aside>
          </main>
        </div>
      </Frame>
      <div className="annotations">
        <span>
          <b>01</b>
          <strong>Order type controls context</strong>Table only appears for dine-in.
        </span>
        <span>
          <b>02</b>
          <strong>Branch-effective pricing</strong>Local price and availability are explicit.
        </span>
        <span>
          <b>03</b>
          <strong>One-screen completion</strong>No route change before confirmation.
        </span>
      </div>
    </Page>
  );
}

const tickets = [
  ["#043", "Table 04", "4 min", "accepted", ["2 × Double Beef Burger", "1 × Iced Coffee"]],
  ["#044", "Takeaway", "1 min", "accepted", ["1 × Margherita Pizza", "1 × Extra cheese"]],
  ["#039", "Table 11", "14 min", "preparing", ["2 × Chicken Fried Rice", "1 × Iced Coffee"]],
  ["#040", "Pickup", "9 min", "preparing", ["3 × Classic Chicken Burger"]],
  ["#042", "Table 08", "22 min", "ready", ["2 × Classic Chicken Burger", "1 × Iced Coffee"]],
];
function KDS() {
  return (
    <Page wide>
      <Title
        num="06"
        title="Kitchen display system"
        text="A high-contrast, glanceable board for one-tap status transitions."
        side={<Badge t="amber">Landscape optimized</Badge>}
      />
      <Frame label="KDS-01 · BURGER HOUSE — COLOMBO">
        <div className="kds">
          <header>
            <Logo />
            <span>
              <small>KITCHEN DISPLAY</small>
              <b>Burger House — Colombo</b>
            </span>
            <Badge t="green">
              <Icon n="wifi" s={12} /> Live
            </Badge>
            <Btn t="dark">Print tickets</Btn>
          </header>
          <main>
            {[
              ["accepted", "ACCEPTED", "Waiting to start"],
              ["preparing", "PREPARING", "In progress"],
              ["ready", "READY", "Awaiting service"],
            ].map((col) => (
              <section key={col[0]}>
                <header>
                  <span>
                    <i className={col[0]} />
                    <b>{col[1]}</b>
                    <em>{tickets.filter((t) => t[3] === col[0]).length}</em>
                  </span>
                  <small>{col[2]}</small>
                </header>
                {tickets
                  .filter((t) => t[3] === col[0])
                  .map((t) => (
                    <article className={`${t[3]} ${t[2] === "22 min" ? "urgent" : ""}`} key={t[0]}>
                      <div>
                        <strong>{t[0]}</strong>
                        <Badge
                          t={t[2] === "22 min" ? "red" : t[3] === "preparing" ? "amber" : "neutral"}
                        >
                          <Icon n="clock" s={12} />
                          {t[2]}
                        </Badge>
                      </div>
                      <p>
                        <b>{t[1]}</b>
                        <small>3 items · POS</small>
                      </p>
                      <ul>
                        {(t[4] as string[]).map((x, i) => (
                          <li key={x}>
                            <b>{x.slice(0, 1)}</b>
                            <span>
                              {x.slice(4)}
                              {i === 0 && <small>Large · Extra cheese</small>}
                            </span>
                          </li>
                        ))}
                      </ul>
                      <button>
                        {t[3] === "accepted"
                          ? "Start preparing"
                          : t[3] === "preparing"
                            ? "Mark ready"
                            : "Ready"}
                      </button>
                    </article>
                  ))}
              </section>
            ))}
          </main>
        </div>
      </Frame>
      <div className="state-row">
        <div className="system-state warning">
          <Icon n="wifi" />
          <span>
            <b>Connection lost</b>
            <small>Live updates are unavailable. Do not process new orders.</small>
          </span>
          <Btn t="outline">Retry</Btn>
        </div>
        <div className="system-state danger">
          <Icon n="alert" />
          <span>
            <b>Order #041 was cancelled</b>
            <small>Remove 1× Margherita Pizza from preparation.</small>
          </span>
          <Btn t="danger">Acknowledge</Btn>
        </div>
      </div>
    </Page>
  );
}

function Customer() {
  return (
    <Page>
      <Title
        num="07"
        title="Customer QR ordering"
        text="Mobile-first guest ordering with explicit table context, modifier validation, and private tracking."
      />
      <div className="phones">
        <MenuPhone />
        <ItemPhone />
        <TrackPhone />
      </div>
    </Page>
  );
}
function Phone({ children }: { children: ReactNode }) {
  return (
    <div className="phone">
      <header>
        <b>9:41</b>
        <span>•••</span>
      </header>
      {children}
    </div>
  );
}
function MenuPhone() {
  return (
    <Phone>
      <div className="menu-hero">
        <div>
          <i>BH</i>
          <span>
            <b>Burger House</b>
            <small>Colombo · Table 08</small>
          </span>
        </div>
        <h2>
          Good food,
          <br />
          made for your table.
        </h2>
        <p>Order directly to Table 08.</p>
      </div>
      <div className="mobile-tabs">
        <b>Popular</b>
        <span>Burgers</span>
        <span>Pizza</span>
        <span>Drinks</span>
      </div>
      <div className="menu-content">
        <h3>
          Popular right now <small>12 items</small>
        </h3>
        {products.slice(0, 3).map((x, i) => (
          <article key={x[0]}>
            <span>
              <b>{x[1]}</b>
              <p>
                {i === 0
                  ? "Crispy chicken, house slaw and signature sauce."
                  : "Freshly prepared with quality ingredients."}
              </p>
              <strong>{x[2]}</strong>
            </span>
            <i className={`food f${i}`}>
              {x[0]}
              <button>+</button>
            </i>
          </article>
        ))}
      </div>
      <button className="mobile-cart">
        <span>
          <b>3</b>
          <Icon n="cart" />
          View cart
        </span>
        <strong>LKR 4,050.00</strong>
      </button>
    </Phone>
  );
}
function ItemPhone() {
  return (
    <Phone>
      <div className="item-image">
        <button>‹</button>CB
      </div>
      <div className="item-copy">
        <Badge t="green">Available</Badge>
        <h2>Classic Chicken Burger</h2>
        <p>Crispy chicken, house slaw, pickles and signature pepper sauce.</p>
        <strong>LKR 1,250.00</strong>
        <h3>
          Choose a size <Badge t="blue">Required · 1</Badge>
        </h3>
        <label>
          <i />
          Regular <b>Included</b>
        </label>
        <label>
          <i className="selected" />
          Large <b>+ LKR 250.00</b>
        </label>
        <h3>
          Add extras <small>Optional · up to 2</small>
        </h3>
        <label>
          <i className="check">✓</i>Extra cheese <b>+ LKR 200.00</b>
        </label>
      </div>
      <div className="item-bottom">
        <span>
          −　<b>2</b>　+
        </span>
        <Btn>Add · LKR 3,400.00</Btn>
      </div>
    </Phone>
  );
}
function TrackPhone() {
  return (
    <Phone>
      <div className="track-top">
        <Logo dark />
        <Badge t="green">Updated now</Badge>
      </div>
      <div className="track">
        <i>
          <Icon n="check" s={28} />
        </i>
        <small>ORDER 261115-042</small>
        <h2>Your order is ready</h2>
        <p>Please let a team member know you’re at Table 08.</p>
        <div className="timeline">
          {[
            ["Received", "12:42 PM"],
            ["Accepted", "12:44 PM"],
            ["Preparing", "12:48 PM"],
            ["Ready", "12:57 PM"],
            ["Completed", "—"],
          ].map((x, i) => (
            <span className={i < 4 ? "done" : ""} key={x[0]}>
              <i>{i < 4 ? "✓" : ""}</i>
              <b>
                {x[0]}
                <small>{x[1]}</small>
              </b>
            </span>
          ))}
        </div>
        <div className="summary">
          <b>
            Order summary <small>3 items</small>
          </b>
          <p>2× Classic Chicken Burger</p>
          <p>1× Iced Coffee</p>
          <strong>
            Total <b>LKR 4,433.00</b>
          </strong>
        </div>
      </div>
    </Phone>
  );
}

function Platform() {
  return (
    <Page wide>
      <Title
        num="08"
        title="Platform administration"
        text="Tenant status administration without operational data access."
      />
      <Frame label="ADMIN-01 · SUPER ADMIN">
        <div className="platform">
          <aside>
            <Logo />
            <small>PLATFORM CONSOLE</small>
            <button className="on">
              <Icon n="grid" />
              Overview
            </button>
            <button>
              <Icon n="store" />
              Tenants
            </button>
            <button>
              <Icon n="layers" />
              Platform settings
            </button>
            <div className="profile">
              <i>SF</i>
              <span>
                <b>Sam Fernando</b>
                <small>SUPER ADMIN</small>
              </span>
            </div>
          </aside>
          <main>
            <header>
              Platform overview <span>SF</span>
            </header>
            <div>
              <h2>Tenant operations</h2>
              <p>Account status and platform adoption at a glance.</p>
              <section className="platform-kpis">
                {[
                  ["Total tenants", "124"],
                  ["Active tenants", "118"],
                  ["Suspended", "6"],
                  ["Registered branches", "387"],
                  ["Active users", "2,846"],
                ].map((x) => (
                  <span key={x[0]}>
                    <small>{x[0]}</small>
                    <b>{x[1]}</b>
                  </span>
                ))}
              </section>
              <Panel title="Tenant directory">
                <div className="tenant-table">
                  {[
                    ["FoodHub Group", "Active", "3", "42"],
                    ["Coastal Dining Co.", "Active", "6", "71"],
                    ["Urban Plate Ltd.", "Suspended", "2", "18"],
                    ["Ceylon Table Group", "Active", "8", "96"],
                  ].map((x, i) => (
                    <span key={x[0]}>
                      <i>{x[0].slice(0, 2).toUpperCase()}</i>
                      <b>{x[0]}</b>
                      <Badge t={i === 2 ? "red" : "green"}>{x[1]}</Badge>
                      <em>{x[2]} branches</em>
                      <em>{x[3]} users</em>
                    </span>
                  ))}
                </div>
              </Panel>
              <div className="privacy">
                <Icon n="shield" />
                <span>
                  <b>Operational data remains private</b>
                  <small>
                    Platform administrators manage tenant status and summary information only.
                  </small>
                </span>
              </div>
            </div>
          </main>
        </div>
      </Frame>
    </Page>
  );
}

function States() {
  const dialogs = [
    [
      "danger",
      "Regenerate QR code?",
      "The previous code for Table 08 will stop working immediately.",
      "Regenerate",
    ],
    [
      "warning",
      "Refund required",
      "This order has LKR 2,500.00 net paid. Refund it before cancelling.",
      "View payments",
    ],
    [
      "blue",
      "This order changed",
      "Another staff member updated order #261115-042.",
      "Refresh order",
    ],
    [
      "blue",
      "Your session expired",
      "Sign in again to continue. Unsaved work is kept locally.",
      "Sign in safely",
    ],
  ];
  return (
    <Page>
      <Title
        num="09"
        title="Dialogs, notifications & states"
        text="Shared feedback patterns make consequences clear and recovery obvious."
      />
      <div className="dialogs">
        {dialogs.map((x, i) => (
          <div key={x[1]}>
            <i className={x[0]}>
              <Icon n={i === 0 ? "grid" : i === 1 ? "receipt" : i === 2 ? "alert" : "lock"} />
            </i>
            <small>
              {i === 0
                ? "DESTRUCTIVE CONFIRMATION"
                : i === 1
                  ? "BUSINESS RULE"
                  : i === 2
                    ? "CONFLICT"
                    : "SESSION"}
            </small>
            <h2>{x[1]}</h2>
            <p>{x[2]}</p>
            <footer>
              <Btn t="ghost">Cancel</Btn>
              <Btn t={x[0] === "danger" ? "danger" : "primary"}>{x[3]}</Btn>
            </footer>
          </div>
        ))}
      </div>
      <div className="feedback">
        <div className="system-state success">
          <Icon n="check" />
          <span>
            <b>Invitation created</b>
            <small>The link is valid for 72 hours.</small>
          </span>
          <Btn t="outline">Copy link</Btn>
        </div>
        <div className="system-state warning">
          <Icon n="alert" />
          <span>
            <b>Price updated since selection</b>
            <small>Total changed from LKR 4,233 to LKR 4,433.</small>
          </span>
          <Btn t="outline">Review</Btn>
        </div>
      </div>
      <Index
        items={[
          "Create restaurant",
          "Create branch",
          "Invite staff",
          "Edit role",
          "Assign branches",
          "Deactivate staff",
          "Reset credentials",
          "Create category",
          "Create menu item",
          "Modifier group",
          "Sold-out",
          "Price override",
          "Create table",
          "QR preview",
          "Regenerate QR",
          "Customize item",
          "Confirm order",
          "Order success",
          "Accept QR",
          "Reject QR",
          "Cancel order",
          "Apply discount",
          "Cash payment",
          "Card payment",
          "Partial payment",
          "Payment success",
          "Refund",
          "Void payment",
          "Order conflict",
          "Price changed",
          "Item unavailable",
          "Suspend tenant",
          "Reactivate tenant",
          "Session expired",
          "Unsaved changes",
          "Network error",
          "Permission denied",
        ]}
      />
    </Page>
  );
}

function Responsive() {
  return (
    <Page>
      <Title
        num="10"
        title="Responsive behavior"
        text="Reference widths define layout decisions, not device assumptions."
      />
      <div className="breakpoints">
        {[
          ["1440", "Desktop", "Persistent sidebar · 12-col"],
          ["1024", "Tablet", "Collapsible nav · 8-col"],
          ["768", "Compact tablet", "Touch-first · 6-col"],
          ["390", "Mobile", "Single column · 4-col"],
        ].map((x) => (
          <div key={x[0]}>
            <b>{x[0]}px</b>
            <strong>{x[1]}</strong>
            <small>{x[2]}</small>
          </div>
        ))}
      </div>
      <div className="devices">
        <div className="device desktop">
          <aside />
          <main>
            <header />
            <section>
              <i />
              <i />
              <i />
              <i />
            </section>
            <article>
              <i />
              <i />
            </article>
          </main>
        </div>
        <div className="device tablet">
          <header />
          <section>
            <i />
            <i />
            <i />
            <i />
          </section>
          <article>
            <i />
            <i />
          </article>
        </div>
        <div className="device mobile">
          <header />
          <section>
            <i />
            <i />
            <i />
          </section>
          <article>
            <i />
            <i />
            <i />
          </article>
        </div>
      </div>
      <div className="rules">
        {[
          ["monitor", "Administration", "Tables become prioritized card lists below 768px."],
          ["cart", "Point of sale", "Order summary becomes a persistent drawer."],
          ["chef", "Kitchen", "Columns scroll horizontally without compressing tickets."],
          ["phone", "Customer", "Sticky actions and bottom-sheet customization."],
        ].map((x) => (
          <Panel title={x[1]} key={x[1]}>
            <Icon n={x[0]} />
            <p>{x[2]}</p>
          </Panel>
        ))}
      </div>
    </Page>
  );
}

function Flows() {
  const flows = [
    [
      "Create POS order",
      [
        "Select type",
        "Choose table",
        "Browse menu",
        "Customize",
        "Review totals",
        "Confirm",
        "Order created",
        "Record payment",
      ],
      "FR-032 · FR-033 · FR-085",
    ],
    [
      "QR customer order",
      [
        "Scan QR",
        "Browse",
        "Customize",
        "Cart",
        "Optional details",
        "Submit",
        "Confirmation",
        "Track",
      ],
      "FR-043–049 · FR-086",
    ],
    [
      "Kitchen service",
      ["Accepted", "New alert", "Start preparing", "Mark ready", "POS notified", "Complete"],
      "FR-050–055",
    ],
    [
      "Split payment",
      [
        "Open order",
        "Record payment",
        "Choose method",
        "Enter amount",
        "Confirm",
        "Update balance",
        "Add payment",
      ],
      "FR-056–060 · FR-088",
    ],
  ];
  return (
    <Page>
      <Title
        num="11"
        title="User flows & prototype map"
        text="Primary paths and shared alternate recovery routes."
      />
      <div className="flows">
        {flows.map((f, fi) => (
          <div key={f[0]}>
            <header>
              <i>{fi + 1}</i>
              <span>
                <b>{f[0]}</b>
                <small>{f[2]}</small>
              </span>
              <Badge>{fi === 1 ? "Customer" : fi === 2 ? "Kitchen" : "Staff"}</Badge>
            </header>
            <main>
              {(f[1] as string[]).map((x, i) => (
                <span key={x}>
                  <i>{i + 1}</i>
                  <b>{x}</b>
                  {i < (f[1] as string[]).length - 1 && <Icon n="arrow" s={13} />}
                </span>
              ))}
            </main>
          </div>
        ))}
      </div>
      <Panel title="Documented alternate paths">
        <div className="alt-paths">
          {[
            "Unavailable item → affected lines → return to order",
            "Price conflict → compare totals → review or confirm",
            "Connection lost → block unsafe live action → refetch",
            "Insufficient permission → explanation → safe return",
            "Positive net payment → refund before cancellation",
            "Stale version → refresh authoritative record",
          ].map((x) => (
            <span key={x}>
              <Icon n="alert" s={15} />
              {x}
            </span>
          ))}
        </div>
      </Panel>
    </Page>
  );
}

const inventory = [
  [
    "AUTH-01–10",
    "Authentication & onboarding",
    "Public / All staff",
    "FR-001–003, 009, 069–075",
    "MVP",
  ],
  ["DASH-01–10", "Business administration", "Owner / Manager", "FR-010–019, 061, 072–075", "MVP"],
  ["MENU-01–10", "Menu & modifiers", "Owner / Manager", "FR-020–026, 076–079", "MVP"],
  ["TABLE-01–07", "Tables & QR", "Owner / Manager", "FR-027–031, 080–081", "MVP"],
  ["POS-01–14", "Point of sale", "Owner / Manager / Cashier", "FR-032–042, 082–085", "MVP"],
  ["ORDER-01–07", "Order management", "Authorized staff", "FR-039–042, 066–067", "MVP"],
  ["PAY-01–11", "Payments & refunds", "Owner / Manager / Cashier", "FR-056–060, 088–091", "MVP"],
  ["KDS-01–11", "Kitchen display", "Kitchen / Manager / Owner", "FR-050–055, 087", "MVP + should"],
  ["CUST-01–18", "Customer QR ordering", "Guest customer", "FR-043–049, 086", "MVP"],
  ["REP-01–08", "Reporting", "Owner / Manager", "FR-061–065, 092–093", "MVP + should"],
  ["AUDIT-01–02", "Audit log", "Owner", "FR-068, 094", "Should"],
  ["ADMIN-01–07", "Platform administration", "Super admin", "FR-014, 095–096", "MVP"],
];
function Handoff() {
  return (
    <Page>
      <Title
        num="12"
        title="Developer handoff"
        text="Screen coverage, permissions, responsiveness, and SRS traceability."
        side={<Badge t="green">112 screens & states mapped</Badge>}
      />
      <div className="handoff">
        {[
          ["12", "Screen groups"],
          ["38", "Component families"],
          ["46", "Dialog patterns"],
          ["5", "Reference widths"],
        ].map((x) => (
          <span key={x[1]}>
            <b>{x[0]}</b>
            <small>{x[1]}</small>
          </span>
        ))}
      </div>
      <div className="inventory">
        <header>
          <span>Screen IDs</span>
          <span>Module</span>
          <span>Permitted roles</span>
          <span>SRS traceability</span>
          <span>Priority</span>
        </header>
        {inventory.map((r) => (
          <div key={r[0]}>
            {r.map((x, i) => (
              <span key={x}>
                {i === 0 ? (
                  <b>{x}</b>
                ) : i === 4 ? (
                  <Badge t={x === "Should" ? "amber" : x.includes("+") ? "blue" : "green"}>
                    {x}
                  </Badge>
                ) : (
                  x
                )}
              </span>
            ))}
          </div>
        ))}
      </div>
      <div className="handoff-notes">
        <Panel title="Implementation conventions">
          <ul>
            <li>Use semantic tokens rather than raw colors.</li>
            <li>Preserve tenant, restaurant, and branch context.</li>
            <li>Hide unauthorized actions rather than implying access.</li>
            <li>Refetch authoritative records after real-time events.</li>
            <li>Use tenant-aware currency and branch-aware time.</li>
          </ul>
        </Panel>
        <Panel title="Open product decisions">
          <ul>
            <li>AD-15 · Formal uptime target</li>
            <li>AD-19 · Hosting provider and region</li>
            <li>AD-20 · Email provider</li>
            <li>AD-21 · Local tax confirmation</li>
            <li>AD-22 · Cashier discount authority</li>
            <li>AD-23 · Retention and export</li>
          </ul>
        </Panel>
        <Panel title="Accessibility checklist">
          <ul>
            <li>WCAG 2.1 AA color contrast</li>
            <li>Visible 2px keyboard focus ring</li>
            <li>44px operational touch targets</li>
            <li>Text and icon reinforce status</li>
            <li>Errors include a recovery action</li>
          </ul>
        </Panel>
      </div>
    </Page>
  );
}

function Panel({
  title,
  children,
  wide = false,
}: {
  title: string;
  children: ReactNode;
  wide?: boolean;
}) {
  return (
    <section className={`panel ${wide ? "wide" : ""}`}>
      <h3>{title}</h3>
      {children}
    </section>
  );
}
function Page({ children, wide = false }: { children: ReactNode; wide?: boolean }) {
  return <div className={`page ${wide ? "wide-page" : ""}`}>{children}</div>;
}
function Frame({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="frame">
      <div className="frame-label">
        <span>{label}</span>
        <i />
        <i />
        <i />
      </div>
      {children}
    </div>
  );
}
function Index({ items }: { items: string[] }) {
  return (
    <div className="index">
      <b>SCREEN SET</b>
      {items.map((x, i) => (
        <span key={x}>
          <small>{String(i + 1).padStart(2, "0")}</small>
          {x}
        </span>
      ))}
    </div>
  );
}

function GuideCard({
  title,
  description,
  children,
  className = "",
}: {
  title: string;
  description?: string;
  children: ReactNode;
  className?: string;
}) {
  return (
    <section className={`guide-card ${className}`}>
      <header>
        <div>
          <h2>{title}</h2>
          {description && <p>{description}</p>}
        </div>
        <Badge>Official standard</Badge>
      </header>
      {children}
    </section>
  );
}

function ThemeSidebar() {
  const groups = [
    {
      label: "Workspace",
      items: [
        ["grid", "Style guide", true],
        ["layers", "Foundations", false],
        ["monitor", "Components", false],
      ],
    },
    {
      label: "Standards",
      items: [
        ["store", "Navigation", false],
        ["receipt", "Data display", false],
        ["bell", "Feedback", false],
        ["phone", "Responsive", false],
      ],
    },
  ];
  return (
    <aside className="theme-sidebar">
      <div className="theme-brand">
        <Logo dark />
        <Badge t="blue">UI 1.0</Badge>
      </div>
      <div className="theme-workspace">
        <i>FG</i>
        <span>
          <small>DESIGN CONTEXT</small>
          <b>FoodHub Group</b>
        </span>
        <button aria-label="Change design context">⌄</button>
      </div>
      <nav>
        {groups.map((group) => (
          <div key={group.label}>
            <small>{group.label}</small>
            {group.items.map((item) => (
              <button className={item[2] ? "active" : ""} key={item[1] as string}>
                <Icon n={item[0] as string} s={18} />
                <span>{item[1]}</span>
                {item[1] === "Components" && <em>38</em>}
                {item[1] === "Feedback" && <b>›</b>}
              </button>
            ))}
          </div>
        ))}
      </nav>
      <div className="theme-role">
        <i>AN</i>
        <span>
          <b>Anika Perera</b>
          <small>OWNER · ALL BRANCHES</small>
        </span>
        <button>•••</button>
      </div>
    </aside>
  );
}

function ThemeGuide() {
  const palette = [
    ["Primary Blue", "#2563EB", "brand.primary"],
    ["Dark Blue", "#1D4ED8", "brand.primary-hover"],
    ["Bright Blue", "#3B82F6", "brand.accent"],
    ["Light Blue", "#DBEAFE", "brand.soft"],
    ["Very Light Blue", "#EFF6FF", "brand.subtle"],
    ["App Background", "#F3F6FC", "surface.canvas"],
    ["White Surface", "#FFFFFF", "surface.primary"],
    ["Primary Text", "#0F172A", "text.primary"],
    ["Secondary Text", "#64748B", "text.secondary"],
    ["Border", "#E2E8F0", "border.default"],
  ];
  return (
    <div className="theme-system">
      <ThemeSidebar />
      <main className="theme-main">
        <header className="theme-header">
          <div>
            <button className="mobile-menu" aria-label="Open navigation">
              <Icon n="grid" />
            </button>
            <span>
              <small>OFFICIAL DESIGN FOUNDATION</small>
              <b>Serveflow Blue Theme</b>
            </span>
          </div>
          <div>
            <Badge t="green">
              <Icon n="check" s={12} /> Approved
            </Badge>
            <button className="theme-icon-button" aria-label="Notifications">
              <Icon n="bell" s={17} />
              <i />
            </button>
            <button className="theme-icon-button" aria-label="Theme settings">
              <Icon n="layers" s={17} />
            </button>
            <span className="theme-avatar">AP</span>
          </div>
        </header>

        <div className="theme-content">
          <section className="theme-intro">
            <div>
              <Badge t="blue">Serveflow design system · v1.0</Badge>
              <h1>
                Clear operations.
                <br />
                Confident service.
              </h1>
              <p>
                A premium light-mode system built for busy restaurant teams: calm surfaces, precise
                hierarchy, generous spacing, and blue accents reserved for navigation and action.
              </p>
              <div>
                <Btn icon="check">Official foundation</Btn>
                <Btn t="outline">WCAG 2.1 AA guidance</Btn>
              </div>
            </div>
            <div className="theme-principles">
              <span>
                <i>
                  <Icon n="layers" />
                </i>
                <b>Calm by default</b>
                <small>White surfaces on a cool blue-gray canvas.</small>
              </span>
              <span>
                <i>
                  <Icon n="arrow" />
                </i>
                <b>Action is obvious</b>
                <small>Gradient blue marks the primary next step.</small>
              </span>
              <span>
                <i>
                  <Icon n="shield" />
                </i>
                <b>Meaning stays semantic</b>
                <small>Status color is limited, accessible, and labeled.</small>
              </span>
            </div>
          </section>

          <GuideCard
            title="Color foundation"
            description="A limited blue-led palette with semantic color reserved for meaning."
            className="palette-guide"
          >
            <div className="official-gradient">
              <div>
                <small>PRIMARY GRADIENT</small>
                <b>Blue 500 → Blue 600 → Blue 700</b>
                <code>linear-gradient(135deg, #3B82F6 0%, #2563EB 50%, #1D4ED8 100%)</code>
              </div>
              <span>Use for active navigation, primary actions, and selected emphasis only.</span>
            </div>
            <div className="official-swatches">
              {palette.map((color) => (
                <div key={color[0]}>
                  <i style={{ backgroundColor: color[1] }} />
                  <b>{color[0]}</b>
                  <code>{color[1]}</code>
                  <small>{color[2]}</small>
                </div>
              ))}
            </div>
            <div className="semantic-strip">
              <span className="semantic-success">
                <i />
                <b>Success</b>
                <code>#16A34A</code>
              </span>
              <span className="semantic-warning">
                <i />
                <b>Warning</b>
                <code>#D97706</code>
              </span>
              <span className="semantic-error">
                <i />
                <b>Error</b>
                <code>#DC2626</code>
              </span>
              <p>Semantic colors never replace brand blue for standard actions.</p>
            </div>
          </GuideCard>

          <div className="theme-two-column">
            <GuideCard
              title="Typography"
              description="Inter · disciplined hierarchy · dark navy ink"
            >
              <div className="official-type">
                <div>
                  <span>Display · 32/40 · 700</span>
                  <b>
                    Restaurant operations,
                    <br />
                    beautifully clear.
                  </b>
                </div>
                <div>
                  <span>Page heading · 28/36 · 700</span>
                  <b>Today at Colombo</b>
                </div>
                <div>
                  <span>Section heading · 20/28 · 650</span>
                  <b>Sales performance</b>
                </div>
                <div>
                  <span>Body · 14/22 · 400</span>
                  <b>Use concise language that supports fast decisions during service.</b>
                </div>
                <div>
                  <span>Label · 12/16 · 600</span>
                  <b>OUTSTANDING BALANCE</b>
                </div>
              </div>
            </GuideCard>
            <GuideCard
              title="Spacing, radius & elevation"
              description="An 8px base rhythm with soft, modern geometry."
            >
              <div className="official-spacing">
                {[4, 8, 12, 16, 24, 32, 40, 48].map((space) => (
                  <span key={space}>
                    <b>{space}</b>
                    <i style={{ width: space * 2 }} />
                  </span>
                ))}
              </div>
              <div className="official-radius">
                <span>
                  <i className="radius-control" />
                  <b>10px</b>
                  <small>Controls</small>
                </span>
                <span>
                  <i className="radius-card" />
                  <b>18px</b>
                  <small>Cards</small>
                </span>
                <span>
                  <i className="radius-modal" />
                  <b>20px</b>
                  <small>Dialogs</small>
                </span>
                <span>
                  <i className="radius-pill" />
                  <b>Full</b>
                  <small>Badges</small>
                </span>
              </div>
              <div className="elevation-note">
                <span className="elevation-sample" />
                <div>
                  <b>Surface elevation / 01</b>
                  <small>0 6px 20px rgba(37, 99, 235, 0.06)</small>
                </div>
              </div>
            </GuideCard>
          </div>

          <GuideCard
            title="Navigation standard"
            description="White, role-aware, collapsible navigation with one unmistakable active destination."
          >
            <div className="navigation-demo">
              <aside>
                <Logo dark />
                <small>OPERATIONS</small>
                <button className="active">
                  <Icon n="grid" />
                  Dashboard
                </button>
                <button>
                  <Icon n="monitor" />
                  Point of Sale
                </button>
                <button>
                  <Icon n="receipt" />
                  Orders <em>8</em>
                </button>
                <button>
                  <Icon n="layers" />
                  Menu management <b>⌄</b>
                </button>
                <button className="nested">Menu items</button>
                <button className="nested">Branch availability</button>
              </aside>
              <div>
                <header>
                  <span>
                    <small>FoodHub Group / All branches</small>
                    <b>Dashboard overview</b>
                  </span>
                  <div>
                    <button>
                      <Icon n="search" s={15} /> Search
                    </button>
                    <Badge t="green">
                      <Icon n="wifi" s={12} /> Live
                    </Badge>
                    <i>AN</i>
                  </div>
                </header>
                <main>
                  <div className="nav-rule">
                    <b>Role-specific structure</b>
                    <p>
                      OWNER, MANAGER, CASHIER, and SUPER_ADMIN receive distinct navigation sets.
                      Hidden permissions do not appear as disabled menu items.
                    </p>
                  </div>
                  <div className="nav-states">
                    <span>
                      <small>DEFAULT</small>
                      <button>
                        <Icon n="store" />
                        Branches
                      </button>
                    </span>
                    <span>
                      <small>HOVER</small>
                      <button className="hover">
                        <Icon n="user" />
                        Staff
                      </button>
                    </span>
                    <span>
                      <small>ACTIVE</small>
                      <button className="active">
                        <Icon n="layers" />
                        Reports
                      </button>
                    </span>
                    <span>
                      <small>COLLAPSED</small>
                      <button className="compact">
                        <Icon n="store" />
                      </button>
                    </span>
                  </div>
                </main>
              </div>
            </div>
            <div className="official-shell-rule">
              <i>
                <Icon n="shield" s={17} />
              </i>
              <span>
                <b>UI Rule — Unified navigation shell</b>
                <p>
                  The sidebar and top navigation must always read as one continuous fixed white
                  surface. The application canvas begins with a 30px inner curve, and that curved
                  junction remains visible while content scrolls.
                </p>
              </span>
              <Badge t="blue">Mandatory</Badge>
            </div>
          </GuideCard>

          <GuideCard
            title="Dashboard surfaces & analytics"
            description="White cards, quiet borders, blue-led data visualization, and restaurant-specific metrics."
          >
            <div className="official-kpis">
              {[
                ["receipt", "Orders today", "148", "+12.4%", "blue"],
                ["layers", "Gross sales", "LKR 286,450", "+8.2%", "blue"],
                ["arrow", "Net sales", "LKR 251,320", "+9.6%", "blue"],
                ["clock", "Open orders", "18", "5 new", "amber"],
              ].map((metric) => (
                <article key={metric[1]}>
                  <div>
                    <i>
                      <Icon n={metric[0]} s={17} />
                    </i>
                    <Badge t={metric[4]}>{metric[3]}</Badge>
                  </div>
                  <small>{metric[1]}</small>
                  <b>{metric[2]}</b>
                  <p>Current business date</p>
                </article>
              ))}
            </div>
            <div className="official-charts">
              <section>
                <header>
                  <span>
                    <b>Net sales</b>
                    <small>Last 7 business days</small>
                  </span>
                  <button>This week　⌄</button>
                </header>
                <div className="line-chart">
                  <span className="chart-label l1">300k</span>
                  <span className="chart-label l2">200k</span>
                  <span className="chart-label l3">100k</span>
                  <i className="gridline g1" />
                  <i className="gridline g2" />
                  <i className="gridline g3" />
                  <svg
                    viewBox="0 0 600 190"
                    preserveAspectRatio="none"
                    aria-label="Net sales trend"
                  >
                    <defs>
                      <linearGradient id="chartFill" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="0%" stopColor="#3B82F6" stopOpacity=".22" />
                        <stop offset="100%" stopColor="#3B82F6" stopOpacity="0" />
                      </linearGradient>
                    </defs>
                    <path
                      d="M0 150 C70 140,80 105,145 112 S225 75,290 91 S380 35,440 57 S530 34,600 18 L600 190 L0 190Z"
                      fill="url(#chartFill)"
                    />
                    <path
                      d="M0 150 C70 140,80 105,145 112 S225 75,290 91 S380 35,440 57 S530 34,600 18"
                      fill="none"
                      stroke="#2563EB"
                      strokeWidth="4"
                    />
                    {[
                      ["0", "150"],
                      ["145", "112"],
                      ["290", "91"],
                      ["440", "57"],
                      ["600", "18"],
                    ].map((dot) => (
                      <circle
                        key={dot[0]}
                        cx={dot[0]}
                        cy={dot[1]}
                        r="5"
                        fill="#fff"
                        stroke="#2563EB"
                        strokeWidth="3"
                      />
                    ))}
                  </svg>
                  <div className="chart-days">
                    <span>Mon</span>
                    <span>Tue</span>
                    <span>Wed</span>
                    <span>Thu</span>
                    <span>Fri</span>
                    <span>Sat</span>
                    <span>Sun</span>
                  </div>
                </div>
              </section>
              <section>
                <header>
                  <span>
                    <b>Orders by source</b>
                    <small>POS and QR ordering</small>
                  </span>
                  <button>7 days　⌄</button>
                </header>
                <div className="bar-chart-demo">
                  {[
                    ["Mon", 44, 26],
                    ["Tue", 61, 34],
                    ["Wed", 53, 41],
                    ["Thu", 73, 46],
                    ["Fri", 84, 55],
                    ["Sat", 96, 63],
                    ["Sun", 76, 48],
                  ].map((bar) => (
                    <span key={bar[0] as string}>
                      <i style={{ height: `${bar[1]}%` }} />
                      <i style={{ height: `${bar[2]}%` }} />
                      <small>{bar[0]}</small>
                    </span>
                  ))}
                </div>
                <div className="chart-legend">
                  <span>
                    <i />
                    POS orders
                  </span>
                  <span>
                    <i />
                    QR orders
                  </span>
                </div>
              </section>
            </div>
          </GuideCard>

          <GuideCard
            title="Core components"
            description="One coherent family for forms, actions, selection, and status."
          >
            <div className="core-components">
              <section>
                <h3>Buttons</h3>
                <div className="component-line">
                  <Btn icon="plus">Primary action</Btn>
                  <Btn t="outline">Secondary</Btn>
                  <Btn t="ghost">Ghost</Btn>
                  <Btn t="danger">Destructive</Btn>
                  <button className="btn" disabled>
                    Disabled
                  </button>
                </div>
                <small className="component-name">
                  Button / [Primary | Secondary | Ghost | Destructive] / [SM | MD | LG] / [State]
                </small>
              </section>
              <section>
                <h3>Inputs & selection</h3>
                <div className="component-line input-line">
                  <label className="official-field">
                    <span>
                      Branch name <b>*</b>
                    </span>
                    <i>Burger House — Colombo</i>
                    <small>Shown to staff and customers.</small>
                  </label>
                  <label className="official-field focus">
                    <span>Tax rate</span>
                    <i>18.00　%</i>
                    <small>Applied to new orders only.</small>
                  </label>
                  <div className="official-select">
                    <small>BRANCH</small>
                    <span>
                      <Icon n="store" s={15} />
                      Colombo <b>⌄</b>
                    </span>
                  </div>
                </div>
              </section>
              <section>
                <h3>Selection & status</h3>
                <div className="component-line">
                  <label className="official-check">
                    <i>✓</i>QR ordering enabled
                  </label>
                  <label className="official-radio">
                    <i />
                    <span>Dine in</span>
                  </label>
                  <label className="official-switch">
                    Auto accept QR orders <i />
                  </label>
                  <Badge t="blue">New</Badge>
                  <Badge t="indigo">Accepted</Badge>
                  <Badge t="amber">Preparing</Badge>
                  <Badge t="green">Ready</Badge>
                  <Badge t="red">Cancelled</Badge>
                </div>
              </section>
            </div>
          </GuideCard>

          <div className="theme-two-column feedback-layout">
            <GuideCard
              title="Dropdown & dialog"
              description="Elevated white surfaces with clear selection and action hierarchy."
            >
              <div className="dropdown-dialog">
                <div className="official-dropdown">
                  <label>
                    <Icon n="search" s={15} />
                    Search branches
                  </label>
                  <small>RECENT</small>
                  <button className="selected">
                    <i>CO</i>
                    <span>
                      <b>Colombo</b>
                      <em>Burger House</em>
                    </span>
                    <Icon n="check" s={14} />
                  </button>
                  <button>
                    <i>KA</i>
                    <span>
                      <b>Kandy</b>
                      <em>Burger House</em>
                    </span>
                  </button>
                  <button>
                    <i>GA</i>
                    <span>
                      <b>Galle</b>
                      <em>Pizza Palace</em>
                    </span>
                  </button>
                </div>
                <div className="official-modal">
                  <i>
                    <Icon n="alert" />
                  </i>
                  <h3>Regenerate QR code?</h3>
                  <p>The previous code for Table 08 will stop working immediately.</p>
                  <div>
                    <Btn t="ghost">Cancel</Btn>
                    <Btn t="danger">Regenerate</Btn>
                  </div>
                </div>
              </div>
            </GuideCard>
            <GuideCard
              title="Toast notifications"
              description="Compact, semantic feedback with optional recovery actions."
            >
              <div className="official-toasts">
                {[
                  ["green", "check", "Payment recorded", "LKR 2,500.00 added to order #042."],
                  ["blue", "bell", "Order accepted", "Order #043 was sent to the kitchen."],
                  [
                    "amber",
                    "wifi",
                    "Connection interrupted",
                    "Live updates are temporarily unavailable.",
                  ],
                  ["red", "alert", "Save failed", "Your changes are still here. Try again."],
                ].map((toast) => (
                  <div className={toast[0]} key={toast[2]}>
                    <i>
                      <Icon n={toast[1]} s={16} />
                    </i>
                    <span>
                      <b>{toast[2]}</b>
                      <small>{toast[3]}</small>
                    </span>
                    <button>×</button>
                  </div>
                ))}
              </div>
            </GuideCard>
          </div>

          <GuideCard
            title="Data table standard"
            description="Minimal separators, readable rows, clear actions, and blue interaction states."
          >
            <div className="official-table">
              <header>
                <span>Order</span>
                <span>Branch / Table</span>
                <span>Status</span>
                <span>Payment</span>
                <span>Total</span>
                <span>Updated</span>
                <span />
              </header>
              {[
                [
                  "261115-042",
                  "Colombo · Table 08",
                  "Ready",
                  "Unpaid",
                  "LKR 4,433.00",
                  "2 min ago",
                ],
                [
                  "261115-041",
                  "Colombo · Takeaway",
                  "Preparing",
                  "Paid",
                  "LKR 2,650.00",
                  "5 min ago",
                ],
                [
                  "261115-040",
                  "Kandy · Table 03",
                  "Completed",
                  "Paid",
                  "LKR 6,200.00",
                  "12 min ago",
                ],
              ].map((row, index) => (
                <div key={row[0]}>
                  <span>
                    <i>
                      <Icon n="receipt" s={14} />
                    </i>
                    <b>{row[0]}</b>
                  </span>
                  <span>{row[1]}</span>
                  <span>
                    <Badge t={index === 0 ? "green" : index === 1 ? "amber" : "emerald"}>
                      {row[2]}
                    </Badge>
                  </span>
                  <span>
                    <Badge t={row[3] === "Paid" ? "green" : "red"}>{row[3]}</Badge>
                  </span>
                  <span>
                    <b>{row[4]}</b>
                  </span>
                  <span>{row[5]}</span>
                  <button>•••</button>
                </div>
              ))}
              <footer>
                <span>Showing 1–3 of 148 orders</span>
                <div>
                  <button>‹</button>
                  <button className="active">1</button>
                  <button>2</button>
                  <button>3</button>
                  <button>›</button>
                </div>
              </footer>
            </div>
          </GuideCard>

          <section className="theme-specs">
            {[
              [
                "Blue, not everywhere",
                "Brand blue guides navigation and action. Most UI remains neutral and white.",
              ],
              [
                "Soft, not vague",
                "18px cards and subtle elevation create separation without heavy visual weight.",
              ],
              [
                "Dense when operational",
                "POS and kitchen retain larger touch targets while admin screens stay comfortably efficient.",
              ],
              [
                "Semantic when needed",
                "Green, amber, and red appear only when status or consequence requires them.",
              ],
            ].map((rule, index) => (
              <div key={rule[0]}>
                <span>{String(index + 1).padStart(2, "0")}</span>
                <b>{rule[0]}</b>
                <p>{rule[1]}</p>
              </div>
            ))}
          </section>
          <footer className="theme-footer">
            <span>
              <Icon n="check" s={15} />
              Official Serveflow Blue Theme · Foundation approved
            </span>
            <small>Future module designs must reuse these tokens and component standards.</small>
          </footer>
        </div>
      </main>
    </div>
  );
}

function LibrarySidebar() {
  const complete = [
    ["layers", "Foundations", "00"],
    ["plus", "Buttons", "A"],
    ["receipt", "Form components", "B"],
    ["grid", "Dropdowns & selection", "C"],
    ["monitor", "Navigation", "D"],
    ["store", "Cards", "E"],
    ["receipt", "Tables", "F"],
    ["check", "Status badges", "G"],
    ["layers", "Modals & dialogs", "H"],
    ["bell", "Toasts & alerts", "I"],
    ["clock", "Loading & states", "J"],
    ["chef", "Serveflow components", "K"],
  ];
  return (
    <aside className="library-sidebar">
      <div className="library-brand">
        <Logo dark />
        <Badge t="blue">Phase 1</Badge>
      </div>
      <div className="library-title">
        <small>DESIGN SYSTEM</small>
        <b>Component library</b>
        <span>Foundations · A–K complete</span>
      </div>
      <nav>
        <small>COMPLETE</small>
        {complete.map((item, index) => (
          <button className={index === 0 ? "active" : ""} key={item[1]}>
            <i>{item[2]}</i>
            <Icon n={item[0]} s={17} />
            <span>{item[1]}</span>
            <b>✓</b>
          </button>
        ))}
      </nav>
      <div className="library-version">
        <span>
          <i />
          Official Blue Theme
        </span>
        <small>Component library · v1.0</small>
      </div>
    </aside>
  );
}

function LibrarySection({
  code,
  title,
  description,
  children,
}: {
  code: string;
  title: string;
  description: string;
  children: ReactNode;
}) {
  return (
    <section className="library-section">
      <header>
        <i>{code}</i>
        <div>
          <h2>{title}</h2>
          <p>{description}</p>
        </div>
        <Badge t="green">Complete</Badge>
      </header>
      {children}
    </section>
  );
}

function ButtonLibrary() {
  return (
    <LibrarySection
      code="A"
      title="Buttons"
      description="Action hierarchy, size, icon placement, and complete interaction states."
    >
      <div className="library-subsection">
        <div className="subsection-title">
          <h3>Variants</h3>
          <p>One primary action per surface whenever possible.</p>
        </div>
        <div className="button-showcase">
          <button className="ds-button primary">
            <Icon n="plus" s={16} />
            Primary
          </button>
          <button className="ds-button secondary">
            <Icon n="receipt" s={16} />
            Secondary
          </button>
          <button className="ds-button outline">Outline</button>
          <button className="ds-button ghost">Ghost</button>
          <button className="ds-button destructive">
            <Icon n="alert" s={16} />
            Destructive
          </button>
          <button className="ds-button icon-only" aria-label="Notifications">
            <Icon n="bell" s={17} />
          </button>
          <button className="ds-button primary loading">
            <span className="ds-spinner" />
            Saving
          </button>
        </div>
        <code className="component-token">
          Button / [Primary | Secondary | Outline | Ghost | Destructive | Icon] / [Size] / [State]
        </code>
      </div>
      <div className="library-split">
        <div className="library-subsection">
          <div className="subsection-title">
            <h3>Sizes</h3>
            <p>Operational interfaces favor medium and large targets.</p>
          </div>
          <div className="button-showcase align-end">
            <button className="ds-button primary sm">Small</button>
            <button className="ds-button primary">Medium</button>
            <button className="ds-button primary lg">Large action</button>
          </div>
          <div className="size-specs">
            <span>
              <b>SM · 34px</b>Compact tables
            </span>
            <span>
              <b>MD · 42px</b>Default UI
            </span>
            <span>
              <b>LG · 48px</b>POS & mobile
            </span>
          </div>
        </div>
        <div className="library-subsection">
          <div className="subsection-title">
            <h3>Icon placement</h3>
            <p>Icons support meaning; labels remain the primary signal.</p>
          </div>
          <div className="button-showcase">
            <button className="ds-button primary">
              <Icon n="plus" s={16} />
              Add item
            </button>
            <button className="ds-button outline">
              Continue
              <Icon n="arrow" s={16} />
            </button>
            <button className="ds-button ghost">
              <Icon n="search" s={16} />
              Search
            </button>
          </div>
        </div>
      </div>
      <div className="library-subsection">
        <div className="subsection-title">
          <h3>Interaction states</h3>
          <p>Focus is always visible and disabled controls never imply availability.</p>
        </div>
        <div className="state-matrix">
          {[
            ["Default", "default"],
            ["Hover", "hover"],
            ["Focus", "focus"],
            ["Pressed", "pressed"],
            ["Disabled", "disabled"],
            ["Loading", "loading"],
          ].map((state) => (
            <span key={state[0]}>
              <small>{state[0]}</small>
              <button
                className={`ds-button primary ${state[1]}`}
                disabled={state[1] === "disabled"}
              >
                {state[1] === "loading" && <span className="ds-spinner" />}
                {state[1] === "loading" ? "Saving" : "Primary action"}
              </button>
            </span>
          ))}
        </div>
      </div>
      <div className="usage-note-bar">
        <Icon n="phone" s={16} />
        <b>Responsive:</b> Buttons become full-width only when the surrounding mobile task benefits
        from one clear action. Icon-only controls retain a 44×44px tap target.
      </div>
    </LibrarySection>
  );
}

function FieldLabel({
  label,
  required,
  children,
  helper,
}: {
  label: string;
  required?: boolean;
  children: ReactNode;
  helper?: string;
}) {
  return (
    <label className="ds-field">
      <span>
        {label}
        {required && <b> *</b>}
      </span>
      {children}
      {helper && <small>{helper}</small>}
    </label>
  );
}

function FormLibrary() {
  return (
    <LibrarySection
      code="B"
      title="Form components"
      description="Readable labels, visible focus, contextual help, validation, and touch-friendly selection."
    >
      <div className="library-subsection">
        <div className="subsection-title">
          <h3>Core inputs</h3>
          <p>Labels remain visible; placeholder text never replaces a label.</p>
        </div>
        <div className="field-grid">
          <FieldLabel label="Text input" required helper="Restaurant-facing display name.">
            <div className="ds-input filled">Burger House</div>
          </FieldLabel>
          <FieldLabel label="Email address" required>
            <div className="ds-input">
              <Icon n="user" s={15} />
              manager@foodhub.lk
            </div>
          </FieldLabel>
          <FieldLabel label="Password">
            <div className="ds-input">
              •••••••••••• <button>Show</button>
            </div>
          </FieldLabel>
          <FieldLabel label="Number input">
            <div className="ds-input">
              12 <span className="input-steppers">⌃⌄</span>
            </div>
          </FieldLabel>
          <FieldLabel label="Currency">
            <div className="ds-input prefix">
              <i>LKR</i>1,250.00
            </div>
          </FieldLabel>
          <FieldLabel label="Percentage">
            <div className="ds-input suffix">
              18.00 <i>%</i>
            </div>
          </FieldLabel>
          <FieldLabel label="Search">
            <div className="ds-input search-input">
              <Icon n="search" s={15} />
              Search menu items <kbd>⌘K</kbd>
            </div>
          </FieldLabel>
          <FieldLabel label="Textarea" helper="42 / 240 characters">
            <div className="ds-input textarea">No onions. Sauce on the side.</div>
          </FieldLabel>
        </div>
      </div>
      <div className="library-subsection">
        <div className="subsection-title">
          <h3>Input states</h3>
          <p>Error messages explain recovery rather than only naming failure.</p>
        </div>
        <div className="field-grid states">
          <FieldLabel label="Default">
            <div className="ds-input">Branch code</div>
          </FieldLabel>
          <FieldLabel label="Focus" helper="Keyboard focus ring is always visible.">
            <div className="ds-input focus">BHC-CMB</div>
          </FieldLabel>
          <FieldLabel label="Filled" helper="Valid format.">
            <div className="ds-input success">
              BHC-CMB <Icon n="check" s={15} />
            </div>
          </FieldLabel>
          <FieldLabel label="Error" helper="Use letters, numbers, and hyphens only.">
            <div className="ds-input error">
              COL 01 <Icon n="alert" s={15} />
            </div>
          </FieldLabel>
          <FieldLabel label="Disabled" helper="Currency cannot change after orders exist.">
            <div className="ds-input disabled">LKR</div>
          </FieldLabel>
          <FieldLabel label="Read only">
            <div className="ds-input readonly">foodhub-group</div>
          </FieldLabel>
        </div>
      </div>
      <div className="library-split">
        <div className="library-subsection">
          <div className="subsection-title">
            <h3>Selection controls</h3>
            <p>Labels and controls share a single generous target.</p>
          </div>
          <div className="selection-stack">
            <label className="ds-check checked">
              <i>
                <Icon n="check" s={13} />
              </i>
              <span>
                <b>QR ordering enabled</b>
                <small>Customers can order from table QR codes.</small>
              </span>
            </label>
            <label className="ds-check">
              <i />
              <span>
                <b>Auto-accept QR orders</b>
                <small>Send valid orders directly to the kitchen.</small>
              </span>
            </label>
            <div className="radio-row">
              <label className="ds-radio selected">
                <i />
                <span>Dine in</span>
              </label>
              <label className="ds-radio">
                <i />
                <span>Takeaway</span>
              </label>
              <label className="ds-radio disabled">
                <i />
                <span>Pickup</span>
              </label>
            </div>
            <label className="ds-switch checked">
              <span>
                <b>Item available</b>
                <small>Visible on the Colombo branch menu.</small>
              </span>
              <i />
            </label>
          </div>
        </div>
        <div className="library-subsection">
          <div className="subsection-title">
            <h3>Value controls</h3>
            <p>Compact values remain easy to operate by touch.</p>
          </div>
          <div className="value-controls">
            <div>
              <small>QUANTITY STEPPER</small>
              <span className="ds-stepper">
                <button>−</button>
                <b>2</b>
                <button>+</button>
              </span>
            </div>
            <div>
              <small>DATE PICKER</small>
              <span className="ds-date">
                <Icon n="clock" s={15} />
                15 Nov 2026 <b>⌄</b>
              </span>
            </div>
            <div>
              <small>DATE RANGE</small>
              <span className="ds-date range">
                <Icon n="clock" s={15} />
                01 Nov 2026 <i />
                15 Nov 2026
              </span>
            </div>
          </div>
        </div>
      </div>
      <div className="library-subsection">
        <div className="subsection-title">
          <h3>File & image upload</h3>
          <p>Upload states retain clear format and size guidance.</p>
        </div>
        <div className="upload-variants">
          <div className="ds-upload">
            <i>
              <Icon n="plus" />
            </i>
            <b>Drop an image here or browse</b>
            <small>PNG, JPG, or WEBP · 4 MB maximum</small>
            <Btn t="outline">Choose image</Btn>
          </div>
          <div className="ds-upload progress">
            <i>CB</i>
            <span>
              <b>classic-chicken-burger.jpg</b>
              <small>Uploading · 68%</small>
              <em>
                <i />
              </em>
            </span>
            <button>×</button>
          </div>
          <div className="ds-upload failed">
            <i>
              <Icon n="alert" />
            </i>
            <span>
              <b>Upload failed</b>
              <small>The image is larger than 4 MB.</small>
            </span>
            <Btn t="outline">Try again</Btn>
          </div>
        </div>
      </div>
      <div className="usage-note-bar">
        <Icon n="phone" s={16} />
        <b>Responsive:</b> Form grids collapse to one column below 768px. Date popovers become
        bottom sheets on small touch screens.
      </div>
    </LibrarySection>
  );
}

function DropdownLibrary() {
  const contextSelectors = [
    ["Tenant selector", "FG", "FoodHub Group", "Owner"],
    ["Restaurant selector", "BH", "Burger House", "2 branches"],
    ["Branch selector", "CO", "Colombo", "Asia/Colombo"],
    ["Role selector", "MA", "Manager", "Branch operations"],
    ["Status filter", "ST", "Preparing", "8 orders"],
  ];
  return (
    <LibrarySection
      code="C"
      title="Dropdowns & selection"
      description="Closed and open selection patterns for hierarchy, filtering, actions, and account context."
    >
      <div className="library-subsection">
        <div className="subsection-title">
          <h3>Context selectors</h3>
          <p>Tenant, restaurant, and branch context remain explicit.</p>
        </div>
        <div className="context-selector-grid">
          {contextSelectors.map((selector, index) => (
            <div className={`context-selector ${index === 2 ? "focus" : ""}`} key={selector[0]}>
              <small>{selector[0]}</small>
              <button>
                <i>{selector[1]}</i>
                <span>
                  <b>{selector[2]}</b>
                  <em>{selector[3]}</em>
                </span>
                <strong>⌄</strong>
              </button>
            </div>
          ))}
        </div>
      </div>
      <div className="open-dropdown-grid">
        <div className="dropdown-specimen">
          <div className="subsection-title">
            <h3>Basic dropdown · Open</h3>
            <p>Selected value is check-marked.</p>
          </div>
          <button className="dropdown-trigger">
            Order status <span>All statuses　⌃</span>
          </button>
          <div className="dropdown-surface basic">
            {[
              "All statuses",
              "New",
              "Accepted",
              "Preparing",
              "Ready",
              "Completed",
              "Cancelled",
            ].map((item, index) => (
              <button className={index === 0 ? "selected" : ""} key={item}>
                <span>{item}</span>
                {index === 0 && <Icon n="check" s={14} />}
              </button>
            ))}
          </div>
        </div>
        <div className="dropdown-specimen">
          <div className="subsection-title">
            <h3>Searchable dropdown · Open</h3>
            <p>Used for larger restaurant and branch sets.</p>
          </div>
          <button className="dropdown-trigger">
            Branch <span>Colombo　⌃</span>
          </button>
          <div className="dropdown-surface searchable">
            <label>
              <Icon n="search" s={15} />
              Search branches
            </label>
            <small>AVAILABLE BRANCHES</small>
            {[
              ["CO", "Colombo", "Burger House"],
              ["KA", "Kandy", "Burger House"],
              ["GA", "Galle", "Pizza Palace"],
            ].map((item, index) => (
              <button className={index === 0 ? "selected" : ""} key={item[1]}>
                <i>{item[0]}</i>
                <span>
                  <b>{item[1]}</b>
                  <em>{item[2]}</em>
                </span>
                {index === 0 && <Icon n="check" s={14} />}
              </button>
            ))}
            <p>No results pattern: “No branches match your search.”</p>
          </div>
        </div>
        <div className="dropdown-specimen">
          <div className="subsection-title">
            <h3>Multi-select · Open</h3>
            <p>Selected values remain visible as removable chips.</p>
          </div>
          <button className="dropdown-trigger chips">
            <span>
              <i>Colombo ×</i>
              <i>Kandy ×</i>
            </span>
            <b>⌃</b>
          </button>
          <div className="dropdown-surface multi">
            <label>
              <Icon n="search" s={15} />
              Find branch
            </label>
            {[
              ["All branches", false],
              ["Colombo", true],
              ["Kandy", true],
              ["Galle", false],
            ].map((item) => (
              <button key={item[0] as string}>
                <i className={item[1] ? "checked" : ""}>{item[1] && <Icon n="check" s={12} />}</i>
                <span>{item[0] as string}</span>
              </button>
            ))}
            <footer>
              <button>Clear</button>
              <Btn>Apply · 2</Btn>
            </footer>
          </div>
        </div>
      </div>
      <div className="library-split menu-dropdowns">
        <div className="library-subsection">
          <div className="subsection-title">
            <h3>Action menu</h3>
            <p>Destructive actions are separated and explicitly labeled.</p>
          </div>
          <div className="action-menu">
            <button>
              <Icon n="receipt" s={15} />
              View details
            </button>
            <button>
              <Icon n="layers" s={15} />
              Edit menu item
            </button>
            <button>
              <Icon n="plus" s={15} />
              Duplicate item
            </button>
            <hr />
            <button className="danger">
              <Icon n="alert" s={15} />
              Deactivate item
            </button>
          </div>
        </div>
        <div className="library-subsection">
          <div className="subsection-title">
            <h3>User profile dropdown</h3>
            <p>Identity, active membership, profile, and safe sign-out.</p>
          </div>
          <div className="profile-menu">
            <header>
              <i>AN</i>
              <span>
                <b>Anika Perera</b>
                <small>anika@foodhub.lk</small>
              </span>
            </header>
            <div>
              <small>ACTIVE WORKSPACE</small>
              <b>
                FoodHub Group <Badge t="blue">Owner</Badge>
              </b>
            </div>
            <button>
              <Icon n="user" s={15} />
              My profile
            </button>
            <button>
              <Icon n="store" s={15} />
              Switch tenant
            </button>
            <button>
              <Icon n="lock" s={15} />
              Change password
            </button>
            <hr />
            <button className="danger">Sign out</button>
          </div>
        </div>
      </div>
      <div className="usage-note-bar">
        <Icon n="phone" s={16} />
        <b>Responsive:</b> Menus remain anchored on desktop and become full-width bottom sheets when
        viewport space would clip options.
      </div>
    </LibrarySection>
  );
}

function NavigationLibrary() {
  return (
    <LibrarySection
      code="D"
      title="Navigation"
      description="Role-aware global navigation, contextual headers, tabs, breadcrumbs, and pagination."
    >
      <div className="library-subsection">
        <div className="subsection-title">
          <h3>Unified application shell</h3>
          <p>
            Mandatory UI rule: white rail and header remain one fixed surface with a persistent
            rounded canvas corner.
          </p>
        </div>
        <div className="shell-specimen">
          <aside>
            <Logo dark />
            <small>OPERATIONS</small>
            <button className="active">
              <Icon n="grid" s={16} />
              Dashboard
            </button>
            <button>
              <Icon n="monitor" s={16} />
              Point of Sale
            </button>
            <button>
              <Icon n="receipt" s={16} />
              Orders <em>8</em>
            </button>
            <small>MANAGEMENT</small>
            <button>
              <Icon n="layers" s={16} />
              Menu management <b>⌄</b>
            </button>
            <button>
              <Icon n="user" s={16} />
              Staff
            </button>
          </aside>
          <section>
            <header>
              <span>
                <small>FoodHub Group / All branches</small>
                <b>Component preview</b>
              </span>
              <div>
                <Badge t="green">
                  <Icon n="wifi" s={12} />
                  Live
                </Badge>
                <i>AN</i>
              </div>
            </header>
            <main>
              <div>
                <b>Unified navigation shell</b>
                <p>The rounded canvas corner stays visible while page content scrolls.</p>
              </div>
              <span />
              <span />
            </main>
          </section>
        </div>
      </div>
      <div className="library-split nav-variants">
        <div className="library-subsection">
          <div className="subsection-title">
            <h3>Sidebar variants</h3>
            <p>Expanded, collapsed, grouped, hover, and active states.</p>
          </div>
          <div className="sidebar-variants">
            <div className="mini-sidebar expanded">
              <Logo dark />
              <small>OPERATIONS</small>
              <button className="active">
                <Icon n="grid" s={15} />
                Dashboard
              </button>
              <button className="hover">
                <Icon n="receipt" s={15} />
                Orders
              </button>
              <button>
                <Icon n="layers" s={15} />
                Menu
              </button>
            </div>
            <div className="mini-sidebar collapsed">
              <Logo dark />
              <button className="active">
                <Icon n="grid" s={16} />
              </button>
              <button>
                <Icon n="receipt" s={16} />
              </button>
              <button>
                <Icon n="layers" s={16} />
              </button>
            </div>
          </div>
        </div>
        <div className="library-subsection">
          <div className="subsection-title">
            <h3>Mobile navigation drawer</h3>
            <p>Full-height overlay with context and safe close action.</p>
          </div>
          <div className="mobile-drawer-demo">
            <header>
              <Logo dark />
              <button>×</button>
            </header>
            <div>
              <small>WORKSPACE</small>
              <b>FoodHub Group</b>
            </div>
            <nav>
              <button className="active">
                <Icon n="grid" s={16} />
                Dashboard
              </button>
              <button>
                <Icon n="monitor" s={16} />
                Point of Sale
              </button>
              <button>
                <Icon n="receipt" s={16} />
                Orders
              </button>
              <button>
                <Icon n="layers" s={16} />
                Menu management
              </button>
            </nav>
            <footer>
              <i>AN</i>
              <span>
                <b>Anika Perera</b>
                <small>Owner</small>
              </span>
            </footer>
          </div>
        </div>
      </div>
      <div className="library-subsection">
        <div className="subsection-title">
          <h3>Local navigation</h3>
          <p>
            Breadcrumbs establish hierarchy; tabs switch peer views; pagination moves through result
            sets.
          </p>
        </div>
        <div className="local-navigation">
          <div>
            <small>BREADCRUMBS</small>
            <nav className="breadcrumbs">
              <button>Restaurant Management</button>
              <span>›</span>
              <button>Menu</button>
              <span>›</span>
              <b>Classic Chicken Burger</b>
            </nav>
          </div>
          <div>
            <small>UNDERLINE TABS</small>
            <nav className="underline-tabs">
              <button className="active">Overview</button>
              <button>Operational settings</button>
              <button>Branch menu</button>
              <button>Activity</button>
            </nav>
          </div>
          <div>
            <small>PILL TABS</small>
            <nav className="pill-tabs">
              <button className="active">All orders</button>
              <button>Open</button>
              <button>Ready</button>
              <button>Completed</button>
            </nav>
          </div>
          <div>
            <small>PAGINATION</small>
            <nav className="ds-pagination">
              <button>‹</button>
              <button className="active">1</button>
              <button>2</button>
              <button>3</button>
              <span>…</span>
              <button>12</button>
              <button>›</button>
            </nav>
          </div>
        </div>
      </div>
      <div className="usage-note-bar">
        <Icon n="shield" s={16} />
        <b>Permissions:</b> Navigation is generated from the active tenant role and branch
        assignment. Unauthorized destinations are hidden rather than displayed as disabled.
      </div>
    </LibrarySection>
  );
}

function StatusPill({
  children,
  tone = "neutral",
  size = "md",
  icon,
  dot = false,
}: {
  children: ReactNode;
  tone?: string;
  size?: "sm" | "md";
  icon?: string;
  dot?: boolean;
}) {
  return (
    <span className={`status-pill ${tone} ${size}`}>
      {dot && <i />}
      {icon && <Icon n={icon} s={size === "sm" ? 11 : 13} />}
      <b>{children}</b>
    </span>
  );
}

function CardLibrary() {
  return (
    <LibrarySection
      code="E"
      title="Cards"
      description="Reusable content containers for metrics, entities, operations, and service tasks."
    >
      <div className="card-showcase">
        <article className="sf-card kpi-card">
          <header>
            <i>
              <Icon n="receipt" />
            </i>
            <StatusPill tone="success" size="sm">
              +12.4%
            </StatusPill>
          </header>
          <small>ORDERS TODAY</small>
          <strong>148</strong>
          <p>Current business date</p>
        </article>
        <article className="sf-card analytics-card">
          <header>
            <span>
              <b>Net sales</b>
              <small>Last 7 business days</small>
            </span>
            <button>Week ⌄</button>
          </header>
          <div className="micro-bars">
            {[35, 52, 44, 67, 58, 83, 72, 94].map((h, i) => (
              <i key={i} style={{ height: `${h}%` }} />
            ))}
          </div>
          <footer>
            <strong>LKR 251,320.00</strong>
            <span>+9.6%</span>
          </footer>
        </article>
        <article className="sf-card summary-card">
          <header>
            <b>Payment summary</b>
            <StatusPill tone="warning" size="sm">
              Partially paid
            </StatusPill>
          </header>
          {[
            ["Order total", "LKR 5,256.90"],
            ["Paid", "LKR 3,000.00"],
            ["Outstanding", "LKR 2,256.90"],
          ].map((x) => (
            <p key={x[0]}>
              <span>{x[0]}</span>
              <b>{x[1]}</b>
            </p>
          ))}
        </article>
        <article className="sf-card action-card">
          <i>
            <Icon n="plus" />
          </i>
          <div>
            <b>Create POS order</b>
            <p>Start a new dine-in, takeaway, or pickup order.</p>
          </div>
          <Icon n="arrow" s={16} />
        </article>
        <article className="sf-card entity-card restaurant">
          <header>
            <i>BH</i>
            <button>•••</button>
          </header>
          <b>Burger House</b>
          <p>Modern burgers and casual dining.</p>
          <footer>
            <StatusPill tone="success" size="sm">
              Active
            </StatusPill>
            <span>2 branches</span>
          </footer>
        </article>
        <article className="sf-card entity-card branch selected">
          <header>
            <i>
              <Icon n="store" />
            </i>
            <StatusPill tone="blue" size="sm">
              Selected
            </StatusPill>
          </header>
          <b>Colombo</b>
          <p>42 Galle Road, Colombo 03</p>
          <footer>
            <span>BHC-CMB</span>
            <span>Asia/Colombo</span>
          </footer>
        </article>
        <article className="sf-card staff-card">
          <header>
            <i>NP</i>
            <span>
              <b>Nimal Perera</b>
              <small>nimal@foodhub.lk</small>
            </span>
            <button>•••</button>
          </header>
          <p>
            <StatusPill tone="blue" size="sm">
              Cashier
            </StatusPill>
            <StatusPill tone="success" size="sm">
              Active
            </StatusPill>
          </p>
          <footer>Colombo branch</footer>
        </article>
        <article className="sf-card menu-card">
          <div className="card-food">
            CB
            <StatusPill tone="success" size="sm">
              Available
            </StatusPill>
          </div>
          <b>Classic Chicken Burger</b>
          <p>Crispy chicken, slaw, pickles, and house sauce.</p>
          <footer>
            <strong>LKR 1,250.00</strong>
            <button>•••</button>
          </footer>
        </article>
        <article className="sf-card table-card">
          <header>
            <i>
              <Icon n="grid" />
            </i>
            <StatusPill tone="success" size="sm">
              Active
            </StatusPill>
          </header>
          <strong>Table 08</strong>
          <p>Capacity · 4 guests</p>
          <footer>
            <span>QR generated</span>
            <button>Preview</button>
          </footer>
        </article>
        <article className="sf-card order-card">
          <header>
            <span>
              <small>ORDER</small>
              <b>#261115-042</b>
            </span>
            <StatusPill tone="success">Ready</StatusPill>
          </header>
          <p>
            <b>Table 08</b>
            <span>3 items · POS</span>
          </p>
          <footer>
            <strong>LKR 4,433.00</strong>
            <StatusPill tone="error" size="sm">
              Unpaid
            </StatusPill>
          </footer>
        </article>
        <article className="sf-card kitchen-card-lib">
          <header>
            <strong>#042</strong>
            <StatusPill tone="warning" icon="clock">
              12 min
            </StatusPill>
          </header>
          <p>Table 08 · 3 items</p>
          <ul>
            <li>
              <b>2</b> Classic Chicken Burger
            </li>
            <li>
              <b>1</b> Iced Coffee
            </li>
          </ul>
          <button>Mark ready</button>
        </article>
        <article className="sf-card payment-card">
          <header>
            <i>
              <Icon n="receipt" />
            </i>
            <span>
              <small>NET PAID</small>
              <strong>LKR 3,000.00</strong>
            </span>
          </header>
          <div>
            <span>
              Total<b>LKR 5,256.90</b>
            </span>
            <span>
              Refunded<b>LKR 0.00</b>
            </span>
          </div>
          <footer>
            <StatusPill tone="warning">Partially paid</StatusPill>
          </footer>
        </article>
      </div>
      <div className="card-state-row">
        <span>
          <small>DEFAULT</small>
          <i className="card-state default" />
        </span>
        <span>
          <small>HOVER</small>
          <i className="card-state hover" />
        </span>
        <span>
          <small>SELECTED</small>
          <i className="card-state selected" />
        </span>
        <span>
          <small>LOADING</small>
          <i className="card-state loading" />
        </span>
        <span>
          <small>EMPTY</small>
          <i className="card-state empty">
            <Icon n="layers" />
          </i>
        </span>
        <span>
          <small>DISABLED</small>
          <i className="card-state disabled" />
        </span>
      </div>
      <div className="usage-note-bar">
        <Icon n="layers" s={16} />
        <b>Usage:</b> Cards group one coherent object or task. Avoid nested cards; use dividers and
        spacing within a card instead.
      </div>
    </LibrarySection>
  );
}

function TableLibrary() {
  const rows = [
    ["261115-042", "Colombo · Table 08", "Ready", "Unpaid", "LKR 4,433.00", "12:57 PM"],
    ["261115-041", "Colombo · Takeaway", "Preparing", "Paid", "LKR 2,650.00", "12:51 PM"],
    ["261115-040", "Kandy · Table 03", "Completed", "Paid", "LKR 6,200.00", "12:44 PM"],
    ["261115-039", "Galle · Pickup", "Cancelled", "Refunded", "LKR 1,850.00", "12:37 PM"],
  ];
  return (
    <LibrarySection
      code="F"
      title="Data tables"
      description="Searchable, sortable, filterable, selectable, paginated, and responsive data display."
    >
      <div className="table-toolbar-lib">
        <div className="ds-input search-input">
          <Icon n="search" s={15} />
          Search orders <kbd>⌘K</kbd>
        </div>
        <button className="ds-button outline sm">Status: All ⌄</button>
        <button className="ds-button outline sm">Branch: All ⌄</button>
        <button className="ds-button outline sm">
          <Icon n="clock" s={14} />
          01–15 Nov
        </button>
        <span>148 results</span>
        <button className="ds-button outline sm">Columns ⌄</button>
      </div>
      <div className="data-table-lib">
        <header>
          <span>
            <i className="table-check" />
            Order <b>↕</b>
          </span>
          <span>Branch / Table</span>
          <span>
            Status <b>↓</b>
          </span>
          <span>Payment</span>
          <span>Total</span>
          <span>Updated</span>
          <span />
        </header>
        {rows.map((r, i) => (
          <div className={i === 1 ? "selected" : ""} key={r[0]}>
            <span>
              <i className={`table-check ${i === 1 ? "checked" : ""}`}>{i === 1 && "✓"}</i>
              <b>{r[0]}</b>
            </span>
            <span>{r[1]}</span>
            <span>
              <StatusPill
                tone={
                  r[2] === "Ready"
                    ? "success"
                    : r[2] === "Preparing"
                      ? "warning"
                      : r[2] === "Cancelled"
                        ? "error"
                        : "complete"
                }
                size="sm"
              >
                {r[2]}
              </StatusPill>
            </span>
            <span>
              <StatusPill
                tone={r[3] === "Paid" ? "success" : r[3] === "Unpaid" ? "error" : "refund"}
                size="sm"
              >
                {r[3]}
              </StatusPill>
            </span>
            <span>
              <b>{r[4]}</b>
            </span>
            <span>{r[5]}</span>
            <button>•••</button>
          </div>
        ))}
        <footer>
          <span>Showing 1–4 of 148</span>
          <label>
            Rows per page <b>25 ⌄</b>
          </label>
          <nav className="ds-pagination">
            <button>‹</button>
            <button className="active">1</button>
            <button>2</button>
            <button>3</button>
            <span>…</span>
            <button>6</button>
            <button>›</button>
          </nav>
        </footer>
      </div>
      <div className="table-examples">
        {[
          ["Staff", "Name · Role · Branches · Status", "Nimal Perera · Cashier · Colombo"],
          ["Restaurants", "Restaurant · Branches · Status", "Burger House · 2 branches · Active"],
          ["Branches", "Branch · Code · Timezone · Status", "Colombo · BHC-CMB · Asia/Colombo"],
          ["Payments", "Time · Method · Amount · Status", "12:52 PM · Cash · LKR 3,000.00"],
        ].map((x) => (
          <article key={x[0]}>
            <b>{x[0]} table</b>
            <small>{x[1]}</small>
            <p>{x[2]}</p>
            <button>View pattern →</button>
          </article>
        ))}
      </div>
      <div className="table-state-grid">
        <div className="table-loading">
          <b>Loading table</b>
          {[1, 2, 3, 4].map((i) => (
            <span key={i}>
              <i />
              <i />
              <i />
              <i />
            </span>
          ))}
        </div>
        <div className="table-empty">
          <i>
            <Icon n="receipt" />
          </i>
          <b>No orders found</b>
          <p>Try changing the date range or clearing filters.</p>
          <Btn t="outline">Clear filters</Btn>
        </div>
        <div className="table-error">
          <i>
            <Icon n="alert" />
          </i>
          <b>Orders could not be loaded</b>
          <p>Check your connection and try again.</p>
          <Btn t="outline">Retry</Btn>
        </div>
        <div className="mobile-table-card">
          <small>MOBILE ROW</small>
          <header>
            <b>#261115-042</b>
            <StatusPill tone="success" size="sm">
              Ready
            </StatusPill>
          </header>
          <p>Colombo · Table 08</p>
          <footer>
            <strong>LKR 4,433.00</strong>
            <button>View details</button>
          </footer>
        </div>
      </div>
      <div className="usage-note-bar">
        <Icon n="phone" s={16} />
        <b>Responsive:</b> Below 768px, essential columns become labeled card rows; filters move
        into a bottom sheet and selection remains available.
      </div>
    </LibrarySection>
  );
}

function BadgeLibrary() {
  const groups = [
    [
      "Order",
      [
        ["NEW", "blue"],
        ["ACCEPTED", "indigo"],
        ["PREPARING", "warning"],
        ["READY", "success"],
        ["COMPLETED", "complete"],
        ["CANCELLED", "error"],
      ],
    ],
    [
      "Payment",
      [
        ["UNPAID", "error"],
        ["PARTIALLY PAID", "warning"],
        ["PAID", "success"],
        ["PARTIALLY REFUNDED", "orange"],
        ["REFUNDED", "refund"],
      ],
    ],
    [
      "Payment record",
      [
        ["SUCCESS", "success"],
        ["FAILED", "error"],
        ["VOIDED", "neutral"],
      ],
    ],
    [
      "General",
      [
        ["ACTIVE", "success"],
        ["INACTIVE", "neutral"],
        ["SUSPENDED", "error"],
      ],
    ],
    [
      "Invitation",
      [
        ["PENDING", "warning"],
        ["ACCEPTED", "success"],
        ["REVOKED", "error"],
        ["EXPIRED", "neutral"],
      ],
    ],
  ];
  return (
    <LibrarySection
      code="G"
      title="Status badges"
      description="Semantic labels with text, optional icons, and dot indicators—never color alone."
    >
      <div className="badge-groups">
        {groups.map((group) => (
          <section key={group[0] as string}>
            <header>
              <b>{group[0] as string}</b>
              <small>Badge / {group[0] as string} / Status</small>
            </header>
            <div>
              {(group[1] as string[][]).map((status) => (
                <StatusPill key={status[0]} tone={status[1]} dot>
                  {status[0]}
                </StatusPill>
              ))}
            </div>
          </section>
        ))}
      </div>
      <div className="badge-variants">
        <div>
          <small>SMALL</small>
          <StatusPill tone="success" size="sm">
            Ready
          </StatusPill>
          <StatusPill tone="error" size="sm">
            Unpaid
          </StatusPill>
        </div>
        <div>
          <small>MEDIUM</small>
          <StatusPill tone="success">Ready</StatusPill>
          <StatusPill tone="error">Unpaid</StatusPill>
        </div>
        <div>
          <small>WITH ICON</small>
          <StatusPill tone="success" icon="check">
            Paid
          </StatusPill>
          <StatusPill tone="warning" icon="clock">
            Preparing
          </StatusPill>
        </div>
        <div>
          <small>DOT INDICATOR</small>
          <StatusPill tone="blue" dot>
            New
          </StatusPill>
          <StatusPill tone="error" dot>
            Cancelled
          </StatusPill>
        </div>
      </div>
    </LibrarySection>
  );
}

function DialogLibrary() {
  const inventory = [
    ["Add Menu Item", "Form modal", "Owner · Manager"],
    ["Invite Staff", "Form modal", "Owner · Manager"],
    ["Confirm POS Order", "Confirmation", "Owner · Manager · Cashier"],
    ["Reject QR Order", "Destructive", "Reason required"],
    ["Cancel Order", "Destructive", "Role and payment rules"],
    ["Apply Discount", "Form modal", "Owner · Manager"],
    ["Record Cash Payment", "Form modal", "Authorized staff"],
    ["Record Card Payment", "Form modal", "External terminal"],
    ["Record Refund", "Destructive form", "Owner · Manager"],
    ["Void Payment", "Destructive", "Owner · Manager"],
    ["Regenerate QR Code", "Destructive", "Invalidates old code"],
    ["Suspend Tenant", "Destructive", "Super admin"],
  ];
  return (
    <LibrarySection
      code="H"
      title="Modals & dialogs"
      description="Reusable modal shells with explicit consequences, validation, loading, success, and error states."
    >
      <div className="dialog-specimens">
        <div className="dialog-demo standard">
          <header>
            <span>
              <small>FORM MODAL</small>
              <b>Add menu item</b>
            </span>
            <button>×</button>
          </header>
          <main>
            <FieldLabel label="Item name" required>
              <div className="ds-input focus">Classic Chicken Burger</div>
            </FieldLabel>
            <div className="dialog-form-row">
              <FieldLabel label="Category" required>
                <div className="ds-input">Burgers　⌄</div>
              </FieldLabel>
              <FieldLabel label="Base price" required>
                <div className="ds-input prefix">
                  <i>LKR</i>1,250.00
                </div>
              </FieldLabel>
            </div>
            <FieldLabel label="Description">
              <div className="ds-input textarea">
                Crispy chicken, house slaw, pickles, and house sauce.
              </div>
            </FieldLabel>
          </main>
          <footer>
            <Btn t="ghost">Cancel</Btn>
            <Btn>Save menu item</Btn>
          </footer>
        </div>
        <div className="dialog-demo confirm">
          <i>
            <Icon n="receipt" />
          </i>
          <small>CONFIRMATION</small>
          <h3>Confirm order #261115-042?</h3>
          <p>Dine in · Table 08 · 3 items</p>
          <div className="dialog-total">
            <span>Total</span>
            <b>LKR 5,256.90</b>
          </div>
          <footer>
            <Btn t="ghost">Review</Btn>
            <Btn>Place order</Btn>
          </footer>
        </div>
        <div className="dialog-demo destructive">
          <i>
            <Icon n="alert" />
          </i>
          <small>DESTRUCTIVE CONFIRMATION</small>
          <h3>Cancel this order?</h3>
          <p>A reason is required. Paid orders must be fully refunded before cancellation.</p>
          <FieldLabel label="Cancellation reason" required>
            <div className="ds-input error">Customer requested cancellation</div>
          </FieldLabel>
          <footer>
            <Btn t="ghost">Keep order</Btn>
            <Btn t="danger">Cancel order</Btn>
          </footer>
        </div>
        <div className="dialog-demo success">
          <i>
            <Icon n="check" />
          </i>
          <small>SUCCESS</small>
          <h3>Payment recorded</h3>
          <p>LKR 3,000.00 cash was added to order #042.</p>
          <div className="change-display">
            <span>Change due</span>
            <b>LKR 500.00</b>
          </div>
          <footer>
            <Btn>Done</Btn>
          </footer>
        </div>
      </div>
      <div className="drawer-sheet-grid">
        <div className="side-drawer-demo">
          <header>
            <span>
              <small>SIDE DRAWER</small>
              <b>Invite staff</b>
            </span>
            <button>×</button>
          </header>
          <main>
            <FieldLabel label="Email" required>
              <div className="ds-input">cashier@foodhub.lk</div>
            </FieldLabel>
            <FieldLabel label="Role" required>
              <div className="ds-input">Cashier　⌄</div>
            </FieldLabel>
            <FieldLabel label="Branches" required>
              <div className="ds-input">Colombo　⌄</div>
            </FieldLabel>
            <div className="inline-validation">
              <Icon n="alert" s={14} />
              Managers may invite CASHIER and KITCHEN_STAFF only.
            </div>
          </main>
          <footer>
            <Btn t="ghost">Cancel</Btn>
            <Btn>Send invitation</Btn>
          </footer>
        </div>
        <div className="bottom-sheet-demo">
          <div />
          <small>MOBILE BOTTOM SHEET</small>
          <h3>Record cash payment</h3>
          <p>Outstanding balance · LKR 2,256.90</p>
          <label>
            Payment amount <b>LKR 2,256.90</b>
          </label>
          <label>
            Cash tendered <b>LKR 3,000.00</b>
          </label>
          <strong>
            Change due <b>LKR 743.10</b>
          </strong>
          <footer>
            <Btn t="ghost">Cancel</Btn>
            <Btn>Record payment</Btn>
          </footer>
        </div>
      </div>
      <div className="dialog-state-row">
        {[
          ["Open", "blue", "Standard modal"],
          ["Validation", "error", "Required reason missing"],
          ["Loading", "warning", "Recording payment…"],
          ["Success", "success", "Refund recorded"],
          ["Error", "error", "Payment failed"],
        ].map((x) => (
          <span key={x[0]}>
            <StatusPill tone={x[1]}>{x[0]}</StatusPill>
            <b>{x[2]}</b>
          </span>
        ))}
      </div>
      <div className="dialog-inventory">
        {inventory.map((item, i) => (
          <span key={item[0]}>
            <i>{String(i + 1).padStart(2, "0")}</i>
            <b>{item[0]}</b>
            <small>
              {item[1]} · {item[2]}
            </small>
          </span>
        ))}
      </div>
    </LibrarySection>
  );
}

function FeedbackLibrary() {
  const toasts = [
    [
      "success",
      "check",
      "Order created successfully.",
      "Order #261115-042 was sent to the kitchen.",
      "View order",
    ],
    [
      "success",
      "check",
      "Payment recorded successfully.",
      "LKR 3,000.00 cash was recorded.",
      "View payment",
    ],
    ["info", "bell", "Staff invitation created.", "The link is valid for 72 hours.", "Copy link"],
    [
      "warning",
      "alert",
      "This item is currently unavailable.",
      "Remove Margherita Pizza to continue.",
      "Review cart",
    ],
    [
      "error",
      "alert",
      "Order was cancelled.",
      "Reason: Customer requested cancellation.",
      "Dismiss",
    ],
  ];
  return (
    <LibrarySection
      code="I"
      title="Toasts & alerts"
      description="Semantic feedback with concise titles, useful descriptions, dismiss, and optional actions."
    >
      <div className="toast-showcase">
        {toasts.map((t) => (
          <div className={`sf-toast ${t[0]}`} key={t[2]}>
            <i>
              <Icon n={t[1]} s={16} />
            </i>
            <span>
              <b>{t[2]}</b>
              <small>{t[3]}</small>
            </span>
            <button className="toast-action">{t[4]}</button>
            <button className="toast-close">×</button>
          </div>
        ))}
      </div>
      <div className="inline-alert-grid">
        <div className="sf-alert success">
          <Icon n="check" />
          <span>
            <b>Menu item updated</b>
            <p>Changes apply to new orders only.</p>
          </span>
          <button>View item</button>
        </div>
        <div className="sf-alert warning">
          <Icon n="alert" />
          <span>
            <b>Price changed since selection</b>
            <p>Review the updated total before confirming.</p>
          </span>
          <button>Review</button>
        </div>
        <div className="sf-alert error">
          <Icon n="alert" />
          <span>
            <b>Refund exceeds refundable amount</b>
            <p>Maximum available refund is LKR 1,500.00.</p>
          </span>
        </div>
        <div className="sf-alert info">
          <Icon n="bell" />
          <span>
            <b>QR auto-accept is enabled</b>
            <p>Valid customer orders go directly to the kitchen.</p>
          </span>
        </div>
      </div>
      <div className="system-banners">
        <div className="connection-banner lost">
          <Icon n="wifi" />
          <span>
            <b>Your connection was lost</b>
            <small>Live order updates are unavailable. Do not process new kitchen orders.</small>
          </span>
          <button>Retry now</button>
          <button>×</button>
        </div>
        <div className="connection-banner restored">
          <Icon n="check" />
          <span>
            <b>Connection restored</b>
            <small>Orders are being refreshed to recover missed updates.</small>
          </span>
          <StatusPill tone="success">Refreshing</StatusPill>
          <button>×</button>
        </div>
        <div className="connection-banner system">
          <Icon n="shield" />
          <span>
            <b>System notification</b>
            <small>FoodHub Group is operating in Asia/Colombo business time.</small>
          </span>
          <button>Learn more</button>
        </div>
      </div>
    </LibrarySection>
  );
}

function StateLibrary() {
  const empties = [
    ["receipt", "No orders", "New orders will appear here."],
    ["layers", "No menu items", "Add the first item to this restaurant."],
    ["user", "No staff", "Invite staff to begin assigning roles."],
    ["store", "No branches", "Create the first physical outlet."],
    ["grid", "No tables", "Add tables before generating QR codes."],
    ["receipt", "No payments", "Payment records will appear here."],
    ["chef", "No kitchen orders", "There are no active orders to prepare."],
    ["cart", "Your cart is empty", "Browse the menu to add an item."],
    ["search", "No search results", "Try a different keyword or clear filters."],
  ];
  const errors = [
    ["400", "Validation error", "Check the highlighted fields and try again."],
    ["401", "Session expired", "Sign in again to continue safely."],
    ["403", "Permission denied", "Your active role cannot perform this action."],
    ["404", "Not found", "The requested record is unavailable."],
    ["409", "Order conflict", "Another staff member updated this order."],
    ["422", "Business rule violation", "Refund the paid amount before cancellation."],
    ["429", "Too many requests", "Wait a moment before trying again."],
    ["500", "Server error", "Something unexpected happened. Reference SF-8D21."],
    ["NET", "Network disconnected", "Reconnect before continuing live operations."],
    ["AUTH", "Unauthorized", "Your membership is inactive or unavailable."],
  ];
  return (
    <LibrarySection
      code="J"
      title="Loading, empty & error states"
      description="Reusable progress, absence, and recovery patterns aligned with SRS problem responses."
    >
      <div className="loading-showcase">
        <div>
          <small>SPINNER</small>
          <span className="large-spinner" />
        </div>
        <div>
          <small>BUTTON LOADING</small>
          <button className="ds-button primary">
            <span className="ds-spinner" />
            Submitting order
          </button>
        </div>
        <div className="card-skeleton">
          <small>CARD SKELETON</small>
          <i />
          <i />
          <i />
        </div>
        <div className="table-skeleton">
          <small>TABLE SKELETON</small>
          {[1, 2, 3].map((i) => (
            <span key={i}>
              <i />
              <i />
              <i />
            </span>
          ))}
        </div>
        <div className="page-skeleton">
          <small>PAGE SKELETON</small>
          <i />
          <span>
            <b />
            <b />
            <b />
          </span>
          <em />
        </div>
        <div className="submission-loader">
          <i>
            <Icon n="receipt" />
          </i>
          <b>Submitting order…</b>
          <p>Keep this page open. Duplicate submission is prevented.</p>
          <span>
            <i />
          </span>
        </div>
      </div>
      <div className="empty-state-grid">
        {empties.map((e) => (
          <article key={e[1]}>
            <i>
              <Icon n={e[0]} />
            </i>
            <b>{e[1]}</b>
            <p>{e[2]}</p>
            <button>{e[1] === "No search results" ? "Clear filters" : "Primary action"}</button>
          </article>
        ))}
      </div>
      <div className="error-state-grid">
        {errors.map((e) => (
          <article key={e[0]}>
            <span>{e[0]}</span>
            <div>
              <b>{e[1]}</b>
              <p>{e[2]}</p>
            </div>
            <button>{e[0] === "409" ? "Refresh" : e[0] === "401" ? "Sign in" : "Try again"}</button>
          </article>
        ))}
      </div>
    </LibrarySection>
  );
}

function SpecializedLibrary() {
  return (
    <LibrarySection
      code="K"
      title="Specialized Serveflow components"
      description="Restaurant-operation patterns composed from the shared components completed in Sections A–J."
    >
      <div className="specialized-group">
        <header>
          <i>
            <Icon n="receipt" />
          </i>
          <span>
            <b>Ordering</b>
            <small>Order composition, status, and totals</small>
          </span>
        </header>
        <div className="special-grid ordering-special">
          <div className="order-summary-component">
            <header>
              <b>Order #261115-042</b>
              <StatusPill tone="warning">Preparing</StatusPill>
            </header>
            <p>Table 08 · Dine in · POS</p>
            <div className="order-item-component">
              <i>2</i>
              <span>
                <b>Classic Chicken Burger</b>
                <small>Large · Extra cheese</small>
              </span>
              <strong>LKR 3,400.00</strong>
            </div>
            <div className="order-item-component">
              <i>1</i>
              <span>
                <b>Iced Coffee</b>
                <small>Regular · No ice</small>
              </span>
              <strong>LKR 650.00</strong>
            </div>
          </div>
          <div className="price-breakdown">
            <b>Price breakdown</b>
            {[
              ["Subtotal", "LKR 4,050.00"],
              ["Discount", "− LKR 0.00"],
              ["Service charge · 10%", "LKR 405.00"],
              ["Tax · 18%", "LKR 801.90"],
            ].map((x) => (
              <span key={x[0]}>
                {x[0]}
                <b>{x[1]}</b>
              </span>
            ))}
            <strong>
              Total <b>LKR 5,256.90</b>
            </strong>
          </div>
          <div>
            <small className="spec-label">ORDER TYPE</small>
            <div className="order-type-selector">
              <button className="active">Dine in</button>
              <button>Takeaway</button>
              <button>Pickup</button>
            </div>
            <small className="spec-label">QUANTITY</small>
            <span className="ds-stepper">
              <button>−</button>
              <b>2</b>
              <button>+</button>
            </span>
          </div>
          <div className="status-timeline">
            <b>Order timeline</b>
            {[
              ["Received", "12:42 PM", "done"],
              ["Accepted", "12:44 PM", "done"],
              ["Preparing", "12:48 PM", "current"],
              ["Ready", "—", ""],
              ["Completed", "—", ""],
            ].map((x) => (
              <span className={x[2]} key={x[0]}>
                <i>{x[2] && "✓"}</i>
                <b>
                  {x[0]}
                  <small>{x[1]}</small>
                </b>
              </span>
            ))}
          </div>
        </div>
      </div>
      <div className="specialized-group">
        <header>
          <i>
            <Icon n="layers" />
          </i>
          <span>
            <b>Menu & POS</b>
            <small>Items, modifiers, branch overrides, incoming orders, and payment choice</small>
          </span>
        </header>
        <div className="special-grid">
          <article className="food-component">
            <i>
              CB
              <StatusPill tone="success" size="sm">
                Available
              </StatusPill>
            </i>
            <b>Classic Chicken Burger</b>
            <p>Crispy chicken, slaw, and house sauce.</p>
            <footer>
              <strong>LKR 1,250.00</strong>
              <button>+</button>
            </footer>
          </article>
          <div className="modifier-component">
            <header>
              <span>
                <b>Choose a size</b>
                <small>Required · Choose 1</small>
              </span>
              <StatusPill tone="blue" size="sm">
                Required
              </StatusPill>
            </header>
            {[
              ["Regular", "Included", false],
              ["Large", "+ LKR 250.00", true],
            ].map((x) => (
              <label key={x[0]}>
                <i className={x[2] ? "selected" : ""} />
                <b>{x[0]}</b>
                <span>{x[1]}</span>
              </label>
            ))}
          </div>
          <div className="availability-component">
            <span>
              <b>Margherita Pizza</b>
              <small>Colombo branch</small>
            </span>
            <label>
              <i />
              <b>Sold out</b>
            </label>
            <div>
              Base <b>LKR 2,200</b>
              <em>Override</em>
              <strong>LKR 2,350</strong>
            </div>
          </div>
          <article className="incoming-order-component">
            <header>
              <span>
                <small>NEW QR ORDER</small>
                <b>#261115-043</b>
              </span>
              <StatusPill tone="blue">New</StatusPill>
            </header>
            <p>Table 04 · 4 items · LKR 6,250.00</p>
            <footer>
              <Btn t="danger">Reject</Btn>
              <Btn>Accept</Btn>
            </footer>
          </article>
          <div className="payment-method-component">
            <b>Payment method</b>
            <button className="active">
              <Icon n="receipt" />
              Cash<small>Calculate change</small>
            </button>
            <button>
              <Icon n="monitor" />
              Card<small>External terminal</small>
            </button>
          </div>
        </div>
      </div>
      <div className="specialized-group">
        <header>
          <i>
            <Icon n="chef" />
          </i>
          <span>
            <b>Kitchen & QR management</b>
            <small>Preparation, elapsed time, tickets, tables, and QR preview</small>
          </span>
        </header>
        <div className="special-grid">
          <article className="kitchen-special">
            <header>
              <strong>#042</strong>
              <span className="elapsed urgent">
                <Icon n="clock" s={13} />
                22 min
              </span>
            </header>
            <p>Table 08 · POS</p>
            <ul>
              <li>
                <b>2</b> Classic Chicken Burger<small>Large · Extra cheese</small>
              </li>
              <li>
                <b>1</b> Iced Coffee
              </li>
            </ul>
            <button>Mark ready</button>
          </article>
          <div className="ticket-preview">
            <small>80 MM KITCHEN TICKET</small>
            <h3>BURGER HOUSE</h3>
            <b>#261115-042</b>
            <p>TABLE 08 · 12:42 PM</p>
            <hr />
            <span>
              2 × CHICKEN BURGER<small>Large · Extra cheese</small>
            </span>
            <span>
              1 × ICED COFFEE<small>No ice</small>
            </span>
            <hr />
            <strong>NO ONIONS</strong>
          </div>
          <article className="qr-table-special">
            <header>
              <i>
                <Icon n="grid" />
              </i>
              <StatusPill tone="success" size="sm">
                Active
              </StatusPill>
            </header>
            <h3>Table 08</h3>
            <p>Capacity · 4</p>
            <div className="fake-qr">
              SF
              <br />
              QR
            </div>
            <footer>
              <button>Download PNG</button>
              <button>Preview</button>
            </footer>
          </article>
        </div>
      </div>
      <div className="specialized-group">
        <header>
          <i>
            <Icon n="receipt" />
          </i>
          <span>
            <b>Payments & system</b>
            <small>Balances, payment history, refunds, context, and live status</small>
          </span>
        </header>
        <div className="special-grid">
          <div className="payment-summary-special">
            <header>
              <b>Payment summary</b>
              <StatusPill tone="warning">Partially paid</StatusPill>
            </header>
            {[
              ["Order total", "LKR 5,256.90"],
              ["Successful payments", "LKR 3,000.00"],
              ["Refunds", "LKR 0.00"],
              ["Outstanding", "LKR 2,256.90"],
            ].map((x) => (
              <p key={x[0]}>
                {x[0]}
                <b>{x[1]}</b>
              </p>
            ))}
          </div>
          <div className="payment-history-special">
            <b>Payment history</b>
            <span>
              <i>
                <Icon n="receipt" s={14} />
              </i>
              <em>
                <b>Cash payment</b>
                <small>12:52 PM · Nimal</small>
              </em>
              <strong>LKR 3,000.00</strong>
              <StatusPill tone="success" size="sm">
                Success
              </StatusPill>
            </span>
            <span>
              <i>
                <Icon n="arrow" s={14} />
              </i>
              <em>
                <b>Partial refund</b>
                <small>1:15 PM · Anika</small>
              </em>
              <strong>− LKR 500.00</strong>
              <StatusPill tone="refund" size="sm">
                Refund
              </StatusPill>
            </span>
          </div>
          <div className="cash-change-special">
            <small>CASH TENDERED</small>
            <strong>LKR 3,000.00</strong>
            <span>
              Applied <b>LKR 2,256.90</b>
            </span>
            <div>
              Change due <b>LKR 743.10</b>
            </div>
          </div>
          <div className="refund-special">
            <header>
              <b>Refund summary</b>
              <StatusPill tone="refund">Partially refunded</StatusPill>
            </header>
            <p>
              Original payment <b>LKR 3,000.00</b>
            </p>
            <p>
              Available to refund <b>LKR 2,500.00</b>
            </p>
            <button>Record refund</button>
          </div>
          <div className="system-special">
            <span className="live-indicator">
              <i />
              <b>Live connection</b>
              <small>Connected</small>
            </span>
            <span className="notification-counter">
              <Icon n="bell" />
              <b>8</b>
            </span>
            <div className="mini-context">
              <i>FG</i>
              <span>
                <small>TENANT</small>
                <b>FoodHub Group</b>
              </span>
              ⌄
            </div>
            <div className="mini-context">
              <i>CO</i>
              <span>
                <small>BRANCH</small>
                <b>Colombo</b>
              </span>
              ⌄
            </div>
          </div>
        </div>
      </div>
    </LibrarySection>
  );
}

function PhaseOneLibrary() {
  return (
    <div className="component-library">
      <LibrarySidebar />
      <main className="library-main">
        <header className="library-header">
          <div>
            <button className="mobile-menu">
              <Icon n="grid" />
            </button>
            <span>
              <small>SERVEFLOW · PHASE 1</small>
              <b>Design System & Reusable Component Library</b>
            </span>
          </div>
          <div>
            <Badge t="green">
              <Icon n="check" s={12} />
              A–K complete
            </Badge>
            <button className="theme-icon-button">
              <Icon n="search" s={16} />
            </button>
            <span className="theme-avatar">AP</span>
          </div>
        </header>
        <div className="library-canvas">
          <section className="library-hero">
            <div>
              <Badge t="blue">Official Blue Theme</Badge>
              <h1>
                Reusable by design.
                <br />
                Consistent by default.
              </h1>
              <p>
                Phase 1 establishes the component foundation for every Serveflow role and module
                without implementing application business logic.
              </p>
            </div>
            <div className="phase-progress">
              <span>
                <b>12</b>
                <small>sections complete</small>
              </span>
              <span>
                <b>11</b>
                <small>component families</small>
              </span>
              <span>
                <b>0</b>
                <small>components deferred</small>
              </span>
            </div>
          </section>
          <LibrarySection
            code="00"
            title="Foundation reference"
            description="Official tokens inherited by every component in this library."
          >
            <div className="foundation-reference">
              <div className="foundation-colors">
                {[
                  ["#2563EB", "Primary"],
                  ["#3B82F6", "Accent"],
                  ["#DBEAFE", "Soft"],
                  ["#F3F6FC", "Canvas"],
                  ["#FFFFFF", "Surface"],
                  ["#0F172A", "Text"],
                  ["#64748B", "Muted"],
                  ["#E2E8F0", "Border"],
                ].map((color) => (
                  <span key={color[1]}>
                    <i style={{ backgroundColor: color[0] }} />
                    <b>{color[1]}</b>
                    <code>{color[0]}</code>
                  </span>
                ))}
              </div>
              <div className="foundation-rules">
                <span>
                  <b>Inter</b>
                  <small>UI typeface</small>
                </span>
                <span>
                  <b>8px</b>
                  <small>Base spacing</small>
                </span>
                <span>
                  <b>10px</b>
                  <small>Control radius</small>
                </span>
                <span>
                  <b>18px</b>
                  <small>Card radius</small>
                </span>
                <span>
                  <b>44px</b>
                  <small>Touch target</small>
                </span>
              </div>
            </div>
          </LibrarySection>
          <ButtonLibrary />
          <FormLibrary />
          <DropdownLibrary />
          <NavigationLibrary />
          <CardLibrary />
          <TableLibrary />
          <BadgeLibrary />
          <DialogLibrary />
          <FeedbackLibrary />
          <StateLibrary />
          <SpecializedLibrary />
          <footer className="theme-footer">
            <span>
              <Icon n="check" s={15} />
              Phase 1 component library · Sections 00 and A–K complete
            </span>
            <small>Visual specification only · No application logic or API integration</small>
          </footer>
        </div>
      </main>
    </div>
  );
}

const dashboardOrders = [
  ["261115-042", "12:57 PM", "Colombo", "Table 08", "POS", "Ready", "Unpaid", "LKR 4,433.00"],
  ["261115-041", "12:51 PM", "Colombo", "Takeaway", "QR", "Preparing", "Paid", "LKR 2,650.00"],
  ["261115-040", "12:44 PM", "Kandy", "Table 03", "POS", "Completed", "Paid", "LKR 6,200.00"],
  ["261115-039", "12:37 PM", "Galle", "Pickup", "POS", "Cancelled", "Refunded", "LKR 1,850.00"],
];

function DashboardSidebar({ role }: { role: "OWNER" | "MANAGER" }) {
  const ownerGroups = [
    ["OVERVIEW", [["grid", "Dashboard"]]],
    [
      "OPERATIONS",
      [
        ["monitor", "Point of Sale"],
        ["receipt", "Orders"],
        ["receipt", "Payments"],
      ],
    ],
    [
      "RESTAURANT MANAGEMENT",
      [
        ["store", "Restaurants"],
        ["store", "Branches"],
        ["layers", "Menu Management"],
        ["grid", "Modifier Groups"],
        ["grid", "Tables & QR Codes"],
      ],
    ],
    [
      "PEOPLE",
      [
        ["user", "Staff Management"],
        ["bell", "Invitations"],
      ],
    ],
    [
      "ANALYTICS",
      [
        ["layers", "Reports"],
        ["shield", "Audit Logs"],
      ],
    ],
    [
      "ADMINISTRATION",
      [
        ["layers", "Tenant Settings"],
        ["user", "My Profile"],
      ],
    ],
  ];
  const managerGroups = [
    ["OVERVIEW", [["grid", "Dashboard"]]],
    [
      "OPERATIONS",
      [
        ["monitor", "Point of Sale"],
        ["receipt", "Orders"],
        ["receipt", "Payments"],
      ],
    ],
    [
      "BRANCH MANAGEMENT",
      [
        ["layers", "Menu Management"],
        ["grid", "Modifier Groups"],
        ["grid", "Tables & QR Codes"],
        ["layers", "Branch Settings"],
      ],
    ],
    [
      "PEOPLE",
      [
        ["user", "Staff Management"],
        ["bell", "Invitations"],
      ],
    ],
    ["ANALYTICS", [["layers", "Branch Reports"]]],
    ["ACCOUNT", [["user", "My Profile"]]],
  ];
  const groups = role === "OWNER" ? ownerGroups : managerGroups;
  return (
    <aside className="dashboard-sidebar">
      <Logo dark />
      <div className="dash-tenant">
        <i>FG</i>
        <span>
          <small>ACTIVE TENANT</small>
          <b>FoodHub Group</b>
        </span>
        <strong>⌄</strong>
      </div>
      <nav>
        {groups.map((group) => (
          <div key={group[0] as string}>
            <small>{group[0] as string}</small>
            {(group[1] as string[][]).map((item, index) => (
              <button className={item[1] === "Dashboard" ? "active" : ""} key={item[1]}>
                <Icon n={item[0]} s={15} />
                <span>{item[1]}</span>
                {item[1] === "Orders" && <em>8</em>}
                {index === 0 && item[1].includes("Management") && <b>⌄</b>}
              </button>
            ))}
          </div>
        ))}
      </nav>
      <footer>
        <i>{role === "OWNER" ? "AN" : "KM"}</i>
        <span>
          <b>{role === "OWNER" ? "Anika Perera" : "Kasun Mendis"}</b>
          <small>{role}</small>
        </span>
        <button>•••</button>
      </footer>
    </aside>
  );
}

function DashboardHeader({ role }: { role: "OWNER" | "MANAGER" }) {
  return (
    <header className="dashboard-header">
      <div>
        <small>FoodHub Group / {role === "OWNER" ? "Overview" : "Colombo branch"}</small>
        <b>Dashboard</b>
      </div>
      <div className="dashboard-context">
        <button className="context-chip">
          <i>FG</i>
          <span>
            <small>TENANT</small>
            <b>FoodHub Group</b>
          </span>
          ⌄
        </button>
        <button className="context-chip">
          <i>CO</i>
          <span>
            <small>SCOPE</small>
            <b>{role === "OWNER" ? "All branches" : "Colombo"}</b>
          </span>
          ⌄
        </button>
        <span className="business-date-chip">
          <small>BUSINESS DATE</small>
          <b>15 Nov 2026</b>
        </span>
        <StatusPill tone="success" icon="wifi">
          Live
        </StatusPill>
        <button className="header-icon">
          <Icon n="bell" s={16} />
          <i>6</i>
        </button>
        <span className="header-avatar">{role === "OWNER" ? "AN" : "KM"}</span>
      </div>
    </header>
  );
}

function DashboardKpi({
  icon,
  label,
  value,
  support,
  tone = "blue",
}: {
  icon: string;
  label: string;
  value: string;
  support: string;
  tone?: string;
}) {
  return (
    <article className={`dashboard-kpi ${tone}`}>
      <header>
        <i>
          <Icon n={icon} s={17} />
        </i>
        <span>{support}</span>
      </header>
      <small>{label}</small>
      <strong>{value}</strong>
    </article>
  );
}

function SalesAnalytics({ manager = false }: { manager?: boolean }) {
  return (
    <div className="sales-analytics">
      <section className="sales-chart-card">
        <header>
          <div>
            <h3>Sales summary</h3>
            <p>{manager ? "Colombo branch" : "All branches"} · Current business date</p>
          </div>
          <button>Hourly　⌄</button>
        </header>
        <div className="sales-chart-area">
          <div className="axis">
            <span>80k</span>
            <span>60k</span>
            <span>40k</span>
            <span>20k</span>
            <span>0</span>
          </div>
          <div className="chart-plot">
            <i className="line l1" />
            <i className="line l2" />
            <i className="line l3" />
            <i className="line l4" />
            <div className="sales-bars">
              {[
                ["8am", 22],
                ["10am", 38],
                ["12pm", 68],
                ["2pm", 54],
                ["4pm", 77],
                ["6pm", 91],
                ["8pm", 64],
              ].map((bar, i) => (
                <span key={bar[0] as string}>
                  <i style={{ height: `${bar[1]}%` }} className={i === 5 ? "selected" : ""} />
                  <small>{bar[0] as string}</small>
                </span>
              ))}
            </div>
            <div className="chart-tooltip">
              <small>6:00 PM</small>
              <b>LKR 68,450.00</b>
              <span>32 orders</span>
            </div>
          </div>
        </div>
      </section>
      <section className="sales-breakdown-card">
        <header>
          <h3>Sales breakdown</h3>
          <Badge>Illustrative</Badge>
        </header>
        {[
          ["Gross sales", "LKR 286,450.00"],
          ["Discounts", "− LKR 12,300.00"],
          ["Service charges", "+ LKR 18,650.00"],
          ["Taxes", "+ LKR 34,820.00"],
          ["Refunds", "− LKR 7,500.00"],
        ].map((x) => (
          <p key={x[0]}>
            <span>{x[0]}</span>
            <b>{x[1]}</b>
          </p>
        ))}
        <footer>
          <span>Net sales</span>
          <strong>{manager ? "LKR 118,420.00" : "LKR 251,320.00"}</strong>
        </footer>
      </section>
      <section className="payment-method-card">
        <header>
          <h3>Payment methods</h3>
          <small>Collected amounts</small>
        </header>
        <div className="payment-donut">
          <i />
          <span>
            <b>LKR 236k</b>
            <small>collected</small>
          </span>
        </div>
        <footer>
          <span>
            <i />
            Cash <b>LKR 142,880</b>
          </span>
          <span>
            <i />
            Card <b>LKR 93,570</b>
          </span>
        </footer>
      </section>
    </div>
  );
}

function OrderAnalytics() {
  return (
    <div className="order-analytics">
      <section>
        <header>
          <h3>Order status</h3>
          <button>View orders →</button>
        </header>
        <div className="status-counts">
          {[
            ["New", "blue", "4"],
            ["Accepted", "indigo", "7"],
            ["Preparing", "warning", "8"],
            ["Ready", "success", "3"],
            ["Completed", "complete", "121"],
            ["Cancelled", "error", "5"],
          ].map((x) => (
            <span key={x[0]}>
              <StatusPill tone={x[1]} size="sm">
                {x[0]}
              </StatusPill>
              <b>{x[2]}</b>
            </span>
          ))}
        </div>
      </section>
      <section>
        <header>
          <h3>Order type</h3>
          <small>148 total</small>
        </header>
        <div className="horizontal-metrics">
          {[
            ["Dine in", 92, "62%"],
            ["Takeaway", 38, "26%"],
            ["Pickup", 18, "12%"],
          ].map((x) => (
            <span key={x[0]}>
              <b>{x[0]}</b>
              <i>
                <em style={{ width: x[2] }} />
              </i>
              <strong>{x[1]}</strong>
            </span>
          ))}
        </div>
      </section>
      <section>
        <header>
          <h3>Order source</h3>
          <small>POS vs QR</small>
        </header>
        <div className="source-blocks">
          <span>
            <i>
              <Icon n="monitor" />
            </i>
            <b>POS</b>
            <strong>109</strong>
            <small>74%</small>
          </span>
          <span>
            <i>
              <Icon n="phone" />
            </i>
            <b>QR</b>
            <strong>39</strong>
            <small>26%</small>
          </span>
        </div>
      </section>
    </div>
  );
}

function OperationalOverview({ manager = false }: { manager?: boolean }) {
  return (
    <div className="operational-grid">
      <section className="incoming-panel">
        <header>
          <div>
            <h3>Incoming QR orders</h3>
            <p>Awaiting acceptance</p>
          </div>
          <StatusPill tone="blue">4 new</StatusPill>
        </header>
        {[
          ["#043", manager ? "Colombo" : "Colombo", "Table 04", "1 min", "LKR 6,250"],
          ["#044", manager ? "Colombo" : "Kandy", "Table 11", "3 min", "LKR 3,850"],
          ["#045", manager ? "Colombo" : "Galle", "Table 02", "4 min", "LKR 2,200"],
        ].map((x) => (
          <article key={x[0]}>
            <i>
              <Icon n="phone" s={15} />
            </i>
            <span>
              <b>
                {x[0]} · {x[2]}
              </b>
              <small>
                {x[1]} · {x[3]} ago
              </small>
            </span>
            <strong>{x[4]}</strong>
            <button>View</button>
          </article>
        ))}
      </section>
      <section className="kitchen-panel">
        <header>
          <div>
            <h3>Kitchen activity</h3>
            <p>Live order preparation</p>
          </div>
          <StatusPill tone="success" icon="wifi">
            Live
          </StatusPill>
        </header>
        {[
          ["Accepted", "7", "indigo"],
          ["Preparing", "8", "warning"],
          ["Ready", "3", "success"],
        ].map((x) => (
          <div key={x[0]}>
            <span>
              <StatusPill tone={x[2]}>{x[0]}</StatusPill>
              <b>{x[1]} orders</b>
            </span>
            <i>
              <em style={{ width: `${Number(x[1]) * 10}%` }} />
            </i>
          </div>
        ))}
        <footer>
          Oldest preparing order <b>#261115-037 · 22 min</b>
        </footer>
      </section>
      <section className="unpaid-panel">
        <div>
          <i>
            <Icon n="alert" />
          </i>
          <span>
            <small>UNPAID COMPLETED ORDERS</small>
            <strong>6</strong>
          </span>
        </div>
        <p>Outstanding across completed orders</p>
        <h3>LKR 18,450.00</h3>
        <button>
          View unpaid orders <Icon n="arrow" s={14} />
        </button>
        <small>Completion and payment status remain independent.</small>
      </section>
    </div>
  );
}

function RecentOrders() {
  return (
    <section className="recent-orders-dashboard">
      <header>
        <div>
          <h3>Recent orders</h3>
          <p>Latest activity across the selected scope</p>
        </div>
        <Btn t="outline">View all orders</Btn>
      </header>
      <div className="dashboard-order-table">
        <div className="head">
          <span>Order</span>
          <span>Business time</span>
          <span>Branch</span>
          <span>Table / Type</span>
          <span>Source</span>
          <span>Order status</span>
          <span>Payment</span>
          <span>Total</span>
          <span />
        </div>
        {dashboardOrders.map((r, i) => (
          <div key={r[0]}>
            <span>
              <b>{r[0]}</b>
            </span>
            <span>{r[1]}</span>
            <span>{r[2]}</span>
            <span>{r[3]}</span>
            <span>
              <StatusPill tone="blue" size="sm">
                {r[4]}
              </StatusPill>
            </span>
            <span>
              <StatusPill
                tone={
                  r[5] === "Ready"
                    ? "success"
                    : r[5] === "Preparing"
                      ? "warning"
                      : r[5] === "Cancelled"
                        ? "error"
                        : "complete"
                }
                size="sm"
              >
                {r[5]}
              </StatusPill>
            </span>
            <span>
              <StatusPill
                tone={r[6] === "Paid" ? "success" : r[6] === "Unpaid" ? "error" : "refund"}
                size="sm"
              >
                {r[6]}
              </StatusPill>
            </span>
            <span>
              <b>{r[7]}</b>
            </span>
            <button>•••</button>
          </div>
        ))}
      </div>
    </section>
  );
}

function QuickActions({ role }: { role: "OWNER" | "MANAGER" }) {
  const owner = [
    ["monitor", "Open POS"],
    ["receipt", "View Orders"],
    ["layers", "Manage Menu"],
    ["store", "Manage Branches"],
    ["user", "Invite Staff"],
    ["layers", "View Reports"],
  ];
  const manager = [
    ["monitor", "Open POS"],
    ["receipt", "View Orders"],
    ["layers", "Manage Menu"],
    ["grid", "Manage Tables"],
    ["user", "Invite Authorized Staff"],
    ["layers", "View Branch Reports"],
  ];
  return (
    <section className="quick-actions-dashboard">
      <header>
        <h3>Quick actions</h3>
        <p>Common tasks for your active role</p>
      </header>
      <div>
        {(role === "OWNER" ? owner : manager).map((x) => (
          <button key={x[1]}>
            <i>
              <Icon n={x[0]} s={16} />
            </i>
            <span>
              <b>{x[1]}</b>
              <small>
                {role === "OWNER" ? "Tenant-authorized action" : "Assigned branch only"}
              </small>
            </span>
            <Icon n="arrow" s={14} />
          </button>
        ))}
      </div>
    </section>
  );
}

function DashboardContent({ role }: { role: "OWNER" | "MANAGER" }) {
  const manager = role === "MANAGER";
  const kpis = manager
    ? [
        ["receipt", "Total Orders", "62", "Colombo only"],
        ["layers", "Gross Sales", "LKR 132,850.00", "Business date"],
        ["arrow", "Net Sales", "LKR 118,420.00", "Business date"],
        ["clock", "Open Orders", "11", "Active now"],
        ["receipt", "Average Order", "LKR 2,142.74", "Illustrative"],
        ["alert", "Unpaid Completed", "3", "Needs review"],
      ]
    : [
        ["receipt", "Total Orders", "148", "Current business date"],
        ["layers", "Gross Sales", "LKR 286,450.00", "Current business date"],
        ["arrow", "Net Sales", "LKR 251,320.00", "Current business date"],
        ["clock", "Open Orders", "18", "Across 3 branches"],
        ["receipt", "Average Order Value", "LKR 1,935.47", "Illustrative"],
        ["alert", "Unpaid Completed", "6", "Needs review"],
      ];
  return (
    <div className="dashboard-content">
      <section className="dashboard-welcome">
        <div>
          <small>Sunday, 15 November 2026</small>
          <h1>Good Morning!</h1>
          <p>
            Welcome back to FoodHub Group.{" "}
            {manager
              ? "You’re viewing Colombo branch operations."
              : "Here’s today’s tenant-wide operating summary."}
          </p>
        </div>
        <div>
          <Btn t="outline">
            <Icon n="receipt" s={15} />
            View orders
          </Btn>
          <Btn>
            <Icon n="monitor" s={15} />
            Open POS
          </Btn>
        </div>
      </section>
      <div className="scope-banner">
        <Icon n="shield" s={15} />
        <span>
          <b>Data scope:</b>{" "}
          {manager
            ? "Colombo branch · Assigned manager access"
            : "FoodHub Group · All branches · Owner access"}
        </span>
        <button>Change scope</button>
      </div>
      <section className="dashboard-kpis">
        {kpis.map((k, i) => (
          <DashboardKpi
            key={k[1]}
            icon={k[0]}
            label={k[1]}
            value={k[2]}
            support={k[3]}
            tone={i === 5 ? "warning" : "blue"}
          />
        ))}
      </section>
      <SalesAnalytics manager={manager} />
      <OrderAnalytics />
      <OperationalOverview manager={manager} />
      <RecentOrders />
      <QuickActions role={role} />
    </div>
  );
}

function DashboardScreen({ role }: { role: "OWNER" | "MANAGER" }) {
  return (
    <div className="dashboard-screen">
      <DashboardSidebar role={role} />
      <main>
        <DashboardHeader role={role} />
        <DashboardContent role={role} />
      </main>
    </div>
  );
}

function ResponsiveDashboards() {
  return (
    <>
      <div className="responsive-dashboard-row">
        <div className="tablet-dashboard">
          <header>
            <button className="responsive-menu-button">☰</button>
            <Logo dark />
            <button className="responsive-context">
              <i>CO</i>
              <span>
                <small>BRANCH</small>
                <b>Colombo</b>
              </span>
              ⌄
            </button>
            <div className="responsive-header-actions">
              <button>
                <Icon n="bell" s={14} />
                <i>3</i>
              </button>
              <span>KM</span>
            </div>
          </header>
          <main>
            <div className="tablet-title">
              <span>
                <small>BUSINESS DATE · 15 NOV</small>
                <b>Good Morning, Kasun</b>
              </span>
            </div>
            <section>
              {[
                ["Orders", "62"],
                ["Net sales", "LKR 118k"],
                ["Open", "11"],
                ["Unpaid", "3"],
              ].map((x) => (
                <article key={x[0]}>
                  <small>{x[0]}</small>
                  <b>{x[1]}</b>
                </article>
              ))}
            </section>
            <div className="tablet-chart">
              <header>
                <b>Sales summary</b>
                <span>This week ⌄</span>
              </header>
              <div>
                {[38, 55, 44, 72, 61, 84, 67].map((h, i) => (
                  <i key={i} style={{ height: `${h}%` }} />
                ))}
              </div>
            </div>
            <div className="tablet-order-list">
              <b>Recent orders</b>
              {dashboardOrders.slice(0, 3).map((r, i) => (
                <span key={r[0]}>
                  <i>
                    <Icon n="receipt" s={13} />
                  </i>
                  <em>
                    <b>#{r[0]}</b>
                    <small>
                      {r[2]} · {r[3]}
                    </small>
                  </em>
                  <StatusPill
                    tone={i === 0 ? "success" : i === 1 ? "warning" : "complete"}
                    size="sm"
                  >
                    {r[5]}
                  </StatusPill>
                </span>
              ))}
            </div>
          </main>
        </div>
        <div className="mobile-dashboard">
          <header>
            <button className="responsive-menu-button">☰</button>
            <Logo dark />
            <div className="responsive-header-actions">
              <button>
                <Icon n="bell" s={14} />
                <i>3</i>
              </button>
              <span>AN</span>
            </div>
          </header>
          <main>
            <small>15 NOV 2026 · ALL BRANCHES</small>
            <h2>Good Morning!</h2>
            <p>FoodHub Group</p>
            <div className="mobile-context">
              <i>FG</i>
              <span>
                <small>SCOPE</small>
                <b>All branches</b>
              </span>
              ⌄
            </div>
            <section>
              {[
                ["Total orders", "148"],
                ["Net sales", "LKR 251k"],
                ["Open orders", "18"],
                ["Unpaid", "6"],
              ].map((x, i) => (
                <article className={i === 3 ? "warning" : ""} key={x[0]}>
                  <small>{x[0]}</small>
                  <b>{x[1]}</b>
                </article>
              ))}
            </section>
            <div className="mobile-chart">
              <header>
                <b>Sales summary</b>
                <span>Today ⌄</span>
              </header>
              <div>
                {[28, 45, 69, 54, 78, 91, 65].map((h, i) => (
                  <i key={i} style={{ height: `${h}%` }} />
                ))}
              </div>
            </div>
            <div className="mobile-orders">
              <header>
                <b>Recent orders</b>
                <button>View all</button>
              </header>
              {dashboardOrders.slice(0, 3).map((r, i) => (
                <article key={r[0]}>
                  <span>
                    <b>#{r[0]}</b>
                    <small>
                      {r[2]} · {r[3]}
                    </small>
                  </span>
                  <StatusPill
                    tone={i === 0 ? "success" : i === 1 ? "warning" : "complete"}
                    size="sm"
                  >
                    {r[5]}
                  </StatusPill>
                  <strong>{r[7]}</strong>
                </article>
              ))}
            </div>
          </main>
        </div>
      </div>
      <div className="responsive-shell-verification">
        <div>
          <i>
            <Icon n="monitor" s={16} />
          </i>
          <span>
            <b>Desktop shell</b>
            <small>Fixed white sidebar · sticky white header · 30px top-left canvas radius</small>
          </span>
          <StatusPill tone="success" size="sm">
            Verified
          </StatusPill>
        </div>
        <div>
          <i>
            <Icon n="grid" s={16} />
          </i>
          <span>
            <b>Tablet shell</b>
            <small>Full-width sticky header · 30px top-left and top-right canvas radii</small>
          </span>
          <StatusPill tone="success" size="sm">
            Verified
          </StatusPill>
        </div>
        <div>
          <i>
            <Icon n="phone" s={16} />
          </i>
          <span>
            <b>Mobile shell</b>
            <small>Full-width sticky header · 30px top-left and top-right canvas radii</small>
          </span>
          <StatusPill tone="success" size="sm">
            Verified
          </StatusPill>
        </div>
      </div>
      <div className="drawer-verification">
        <div className="drawer-open-demo">
          <aside>
            <header>
              <Logo dark />
              <button>×</button>
            </header>
            <div>
              <small>ACTIVE CONTEXT</small>
              <b>FoodHub Group · Colombo</b>
            </div>
            <nav>
              <button className="active">
                <Icon n="grid" s={15} />
                Dashboard
              </button>
              <button>
                <Icon n="monitor" s={15} />
                Point of Sale
              </button>
              <button>
                <Icon n="receipt" s={15} />
                Orders
              </button>
              <button>
                <Icon n="layers" s={15} />
                Menu Management
              </button>
            </nav>
            <footer>
              <i>KM</i>
              <span>
                <b>Kasun Mendis</b>
                <small>Manager · Colombo</small>
              </span>
            </footer>
          </aside>
          <main>
            <span>
              Navigation drawer opens above the content canvas and below no interactive layer.
            </span>
          </main>
        </div>
        <div>
          <Badge t="blue">Drawer-open state</Badge>
          <h3>Navigation drawer behavior</h3>
          <p>
            The drawer overlays dashboard content with a dimmed backdrop, preserves the sticky
            header context, prevents background interaction, and closes through the explicit close
            control or backdrop.
          </p>
          <ul>
            <li>No horizontal overflow</li>
            <li>44px navigation targets</li>
            <li>Focus remains inside the drawer</li>
          </ul>
        </div>
      </div>
    </>
  );
}

function DashboardStates() {
  return (
    <div className="dashboard-state-grid">
      <article className="dashboard-loading-state">
        <header>
          <span />
          <span />
        </header>
        <div className="skeleton-kpis">
          {[1, 2, 3, 4, 5, 6].map((i) => (
            <i key={i} />
          ))}
        </div>
        <div className="skeleton-panels">
          <i />
          <i />
        </div>
        <small>Loading dashboard</small>
      </article>
      <article className="dashboard-empty-state">
        <i>
          <Icon n="receipt" />
        </i>
        <h3>No orders yet</h3>
        <p>Set up the menu and dining tables, then open POS to create the first order.</p>
        <div>
          <Btn t="outline">Add menu items</Btn>
          <Btn>Open POS</Btn>
        </div>
        <small>Sales charts and order analytics will appear after the first order.</small>
      </article>
      <article className="dashboard-error-state">
        <i>
          <Icon n="alert" />
        </i>
        <h3>Dashboard data could not be loaded</h3>
        <p>
          We couldn’t retrieve the current business-date summary. Your data has not been changed.
        </p>
        <Btn t="outline">Try again</Btn>
        <small>Reference · SF-DASH-8D21</small>
      </article>
      <article className="dashboard-restricted-state">
        <i>
          <Icon n="shield" />
        </i>
        <h3>Colombo branch access</h3>
        <p>
          Your Manager membership is limited to Colombo. Tenant-wide totals and unassigned branches
          are not available.
        </p>
        <StatusPill tone="blue">Manager · Colombo</StatusPill>
        <small>Unauthorized actions are hidden from navigation and quick actions.</small>
      </article>
    </div>
  );
}

function DashboardNotifications() {
  const notes = [
    ["phone", "New QR order received", "#261115-043 · Table 04 · Colombo", "blue"],
    ["check", "Order ready for collection", "#261115-042 · Table 08", "success"],
    ["receipt", "Payment recorded", "LKR 3,000.00 cash · #042", "success"],
    ["alert", "Item marked sold out", "Margherita Pizza · Colombo", "warning"],
  ];
  return (
    <div className="dashboard-notification-showcase">
      <div className="notification-popover">
        <header>
          <span>
            <b>Notifications</b>
            <small>6 unread</small>
          </span>
          <button>Mark all read</button>
        </header>
        {notes.map((n) => (
          <article key={n[1]}>
            <i className={n[3]}>
              <Icon n={n[0]} s={15} />
            </i>
            <span>
              <b>{n[1]}</b>
              <small>{n[2]}</small>
              <em>Just now</em>
            </span>
            <button>•••</button>
          </article>
        ))}
        <footer>View all notifications</footer>
      </div>
      <div className="dashboard-toast-stack">
        <div className="sf-toast warning">
          <i>
            <Icon n="wifi" s={16} />
          </i>
          <span>
            <b>Connection lost</b>
            <small>Live updates are temporarily unavailable.</small>
          </span>
          <button className="toast-action">Retry</button>
          <button className="toast-close">×</button>
        </div>
        <div className="sf-toast success">
          <i>
            <Icon n="check" s={16} />
          </i>
          <span>
            <b>Connection restored</b>
            <small>Orders are being refreshed.</small>
          </span>
          <button className="toast-close">×</button>
        </div>
        <div className="connection-dashboard-banner">
          <Icon n="wifi" />
          <span>
            <b>Live updates unavailable</b>
            <small>
              Do not rely on this dashboard for new-order activity until the connection returns.
              Offline operation is not supported.
            </small>
          </span>
          <button>Retry now</button>
        </div>
      </div>
    </div>
  );
}

function PhaseTwoShowcase() {
  const sections = [
    ["01", "Owner · Desktop"],
    ["02", "Manager · Desktop"],
    ["03", "Tablet & Mobile"],
    ["04", "Dashboard states"],
    ["05", "Notifications"],
  ];
  return (
    <div className="phase-two">
      <aside className="phase-two-nav">
        <div>
          <Logo dark />
          <Badge t="blue">Phase 2</Badge>
        </div>
        <span>
          <small>DESIGN SHOWCASE</small>
          <b>Owner & Manager Dashboard</b>
        </span>
        <nav>
          {sections.map((s, i) => (
            <button className={i === 0 ? "active" : ""} key={s[0]}>
              <i>{s[0]}</i>
              <span>{s[1]}</span>
              {i < 2 && <b>1440</b>}
            </button>
          ))}
        </nav>
        <footer>
          <i />
          <span>
            <b>UI/UX specification</b>
            <small>No application logic</small>
          </span>
        </footer>
      </aside>
      <main className="phase-two-main">
        <header>
          <div>
            <button className="showcase-responsive-menu">
              <Icon n="grid" s={17} />
            </button>
            <span className="showcase-responsive-logo">
              <Logo dark />
            </span>
            <span className="showcase-header-title">
              <small>SERVEFLOW · PHASE 2</small>
              <b>Owner & Manager Dashboard</b>
            </span>
          </div>
          <div>
            <Badge t="green">
              <Icon n="check" s={12} />
              SRS aligned
            </Badge>
            <span>Desktop · Tablet · Mobile</span>
          </div>
        </header>
        <div className="phase-two-canvas">
          <div className="dashboard-shell-rule">
            <i>
              <Icon n="shield" s={17} />
            </i>
            <span>
              <b>Global UI Rule — Unified Dashboard Shell</b>
              <p>
                Every Serveflow dashboard uses one continuous white sidebar and top header surface.
                Desktop uses a persistent 30px top-left canvas corner. Tablet and mobile use the
                actual content canvas with both 30px top corners beneath a sticky white header.
              </p>
            </span>
            <Badge t="blue">Mandatory</Badge>
          </div>
          <section className="phase-title">
            <div>
              <Badge t="blue">01 · Owner dashboard</Badge>
              <h1>Owner Dashboard — Desktop</h1>
              <p>
                Tenant-wide business-date visibility with operational context, analytics, and
                role-appropriate actions.
              </p>
            </div>
            <span>Reference width · 1440px</span>
          </section>
          <div className="dashboard-frame">
            <div className="frame-label">
              <span>OWNER DASHBOARD · FOODHUB GROUP · ALL BRANCHES</span>
              <i />
              <i />
              <i />
            </div>
            <DashboardScreen role="OWNER" />
          </div>
          <section className="phase-title">
            <div>
              <Badge t="blue">02 · Manager dashboard</Badge>
              <h1>Manager Dashboard — Desktop</h1>
              <p>
                Branch-scoped operations for assigned locations only, with tenant-level
                administration removed.
              </p>
            </div>
            <span>Reference width · 1440px</span>
          </section>
          <div className="dashboard-frame manager-frame">
            <div className="frame-label">
              <span>MANAGER DASHBOARD · ASSIGNED BRANCH: COLOMBO</span>
              <i />
              <i />
              <i />
            </div>
            <DashboardScreen role="MANAGER" />
          </div>
          <section className="phase-title">
            <div>
              <Badge t="blue">03 · Responsive</Badge>
              <h1>Tablet & Mobile Dashboard</h1>
              <p>
                Condensed navigation, touch-friendly context controls, responsive charts, and order
                cards.
              </p>
            </div>
            <span>1024px · 768px · 390px</span>
          </section>
          <ResponsiveDashboards />
          <section className="phase-title">
            <div>
              <Badge t="blue">04 · Interaction states</Badge>
              <h1>Loading, Empty, Error & Restricted</h1>
              <p>Reusable dashboard-level recovery and access patterns.</p>
            </div>
          </section>
          <DashboardStates />
          <section className="phase-title">
            <div>
              <Badge t="blue">05 · Notifications</Badge>
              <h1>Notifications & Connection Feedback</h1>
              <p>Supported operational events and explicit live-connection states.</p>
            </div>
          </section>
          <DashboardNotifications />
          <footer className="theme-footer">
            <span>
              <Icon n="check" s={15} />
              Phase 2 dashboard showcase complete
            </span>
            <small>Visual design only · No API, WebSocket, or business logic</small>
          </footer>
        </div>
      </main>
    </div>
  );
}

export default function App() {
  const [phase, setPhase] = useState<"library" | "dashboard">("dashboard");
  return (
    <>
      <div className="phase-switcher">
        <button className={phase === "library" ? "active" : ""} onClick={() => setPhase("library")}>
          Phase 1 · Components
        </button>
        <button
          className={phase === "dashboard" ? "active" : ""}
          onClick={() => setPhase("dashboard")}
        >
          Phase 2 · Dashboard
        </button>
      </div>
      {phase === "library" ? <PhaseOneLibrary /> : <PhaseTwoShowcase />}
    </>
  );
}
