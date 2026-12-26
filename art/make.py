"""python3 art/make.py [module ...] : writes every model, texture and blockstate of Freeform."""
import importlib, sys
from build import write
MODULES = ["blocks_core", "blocks_modules", "blocks_controls", "rail", "gui"]
def main():
    for m in sys.argv[1:] or MODULES:
        try: mod = importlib.import_module(m)
        except ModuleNotFoundError as e:
            if e.name == m: continue
            raise
        for fn in mod.ALL:
            sh, models = fn(); write(models, sh); print("wrote", sh.name, f"{sh.n}x{sh.n}", len(models), "models")
        mod.states()
if __name__ == "__main__": main()
