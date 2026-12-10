package main

import (
	"context"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"pocketagent/server/internal/app"
	"pocketagent/server/internal/db"
)

func main() {
	logger := slog.New(slog.NewJSONHandler(os.Stdout, &slog.HandlerOptions{
		Level: slog.LevelInfo,
	}))
	slog.SetDefault(logger)

	cfg := app.LoadConfig()
	if cfg.DatabaseURL == "" {
		slog.Error("DATABASE_URL is required")
		os.Exit(1)
	}

	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	serverApp, err := app.New(ctx, cfg)
	if err != nil {
		slog.Error("start app", "error", err)
		os.Exit(1)
	}
	defer serverApp.Close()

	if err := db.Migrate(ctx, serverApp.DB()); err != nil {
		slog.Error("migrate database", "error", err)
		os.Exit(1)
	}
	if err := app.ApplySchoolPacks(ctx, serverApp.DB()); err != nil {
		slog.Error("apply school packs", "error", err)
		os.Exit(1)
	}
	if err := app.BackfillSchoolBindings(ctx, serverApp.DB()); err != nil {
		slog.Error("backfill school bindings", "error", err)
		os.Exit(1)
	}
	if err := app.ApplyBotPacks(ctx, serverApp.DB()); err != nil {
		slog.Error("apply bot packs", "error", err)
		os.Exit(1)
	}

	go serverApp.RunJobs(ctx)

	httpServer := &http.Server{
		Addr:              cfg.Addr,
		Handler:           serverApp.Router(),
		ReadHeaderTimeout: 10 * time.Second,
		ReadTimeout:       30 * time.Second,
		WriteTimeout:      60 * time.Second,
		IdleTimeout:       90 * time.Second,
	}

	go func() {
		slog.Info("social backend listening", "addr", cfg.Addr)
		if err := httpServer.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			slog.Error("http server", "error", err)
			stop()
		}
	}()

	<-ctx.Done()
	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	if err := httpServer.Shutdown(shutdownCtx); err != nil {
		slog.Error("shutdown", "error", err)
	}
}
