import { Children, isValidElement, useState, type ReactElement, type ReactNode } from 'react';

interface TabItem<T extends string = string> {
  key: T;
  label: ReactNode;
  children?: ReactNode;
}

interface TabsProps<T extends string = string> {
  activeKey?: T;
  defaultActiveKey?: T;
  onChange?: (key: T) => void;
  centered?: boolean;
  className?: string;
  contentClassName?: string;
  items?: TabItem<T>[];
  children?: ReactNode;
}

function TabsRoot<T extends string = string>({ activeKey, defaultActiveKey, onChange, centered = false, className = '', contentClassName = '', items, children }: TabsProps<T>) {
  const panels = items
    ? items
    : Children.toArray(children)
        .filter(isValidElement)
        .map((child) => {
          const props = (child as ReactElement<TabPanelProps<T>>).props;
          return { key: props.id, label: props.label, children: props.children };
        });
  const tabItems = panels.map((panel) => ({ key: panel.key, label: panel.label, children: panel.children }));
  const [internalActiveKey, setInternalActiveKey] = useState<T | undefined>(defaultActiveKey || tabItems[0]?.key);
  const currentKey = activeKey || internalActiveKey || tabItems[0]?.key;
  const activeItem = tabItems.find((item) => item.key === currentKey);
  const handleChange = (key: T) => {
    if (activeKey === undefined) {
      setInternalActiveKey(key);
    }
    onChange?.(key);
  };

  return (
    <div className={className}>
      <div className={`flex items-center gap-6 border-b border-slate-200 ${centered ? 'justify-center' : ''}`}>
        {tabItems.map((item) => {
          const active = item.key === currentKey;
          return (
            <button
              key={item.key}
              type="button"
              onClick={() => handleChange(item.key)}
              className={`-mb-px border-b-2 px-1 py-2 text-sm font-medium transition-colors duration-200 ${
                active
                  ? 'border-blue-600 text-blue-700'
                  : 'border-transparent text-slate-500 hover:border-slate-300 hover:text-slate-800'
              }`}
            >
              {item.label}
            </button>
          );
        })}
      </div>
      <div className={`mt-3 ${contentClassName}`}>{activeItem?.children}</div>
    </div>
  );
}

interface TabPanelProps<T extends string = string> {
  id: T;
  label: ReactNode;
  children?: ReactNode;
}

// eslint-disable-next-line @typescript-eslint/no-unused-vars
function TabPanel<T extends string = string>(_: TabPanelProps<T>) {
  return null;
}

const Tabs = Object.assign(TabsRoot, { Panel: TabPanel });

export default Tabs;
