export function Header() {
  return (
    <header className="site-nav">
      <div className="mx-auto flex h-full max-w-[680px] items-center justify-between px-5 sm:px-6">
        <div className="flex items-center gap-2.5">
          <img
            src="/favicon.svg"
            alt="重科课表"
            width={26}
            height={26}
            className="h-[26px] w-[26px] rounded-[8px] shadow-[0_1px_4px_rgba(0,0,0,0.12)]"
          />
          <span className="text-[15.5px] font-semibold tracking-tight text-ink">重科课表安装器</span>
        </div>
        <a
          href="https://cqust.msfxp.top"
          target="_blank"
          rel="noopener noreferrer"
          className="inline-flex h-8 items-center rounded-full bg-surface px-3.5 text-[12.5px] font-medium text-muted no-underline transition-colors hover:text-ink"
        >
          返回官网
        </a>
      </div>
    </header>
  );
}
