(ns scittle-repl
  "Start the Scittle Dev REPL, for experimenting with Scittle code.

   Calva's 'Scittle Dev REPL' connect sequence runs the WebSocket relay
   inside Calva and waits for a browser to connect. The browser is a Flare
   webview with Scittle and its nREPL client. The client connects once, when
   the page loads, so the flare opens after Calva's relay listens.

   Usage: run this script. The workspace activation script runs it too."
  (:require [joyride.core :as joyride]
            [joyride.flare :as flare]
            [promesa.core :as p]
            [repl-connect]
            ["vscode" :as vscode]))

;; Must match webSocketPort of the 'Scittle Dev REPL' connect sequence
(def websocket-port 31338)
(def connect-sequence "Scittle Dev REPL")
(def session-key "scittle-dev-repl")
(def flare-key :sidebar-1)

(defn- port-listening?+ [port]
  (js/Promise.
   (fn [resolve _reject]
     (let [net (js/require "net")
           socket (.connect net port "127.0.0.1")]
       (.on socket "connect" (fn []
                               (.end socket)
                               (resolve true)))
       (.on socket "error" (fn [_]
                             (resolve false)))))))

(defn- ^:async wait-for-port!+ [port timeout-ms]
  (loop [waited 0]
    (cond
      (await (port-listening?+ port)) true
      (>= waited timeout-ms) false
      :else (do (await (p/delay 200))
                (recur (+ waited 200))))))

(def ^:private flare-css
  "body {
    font-family: var(--vscode-font-family);
    padding: 20px;
    background: var(--vscode-editor-background);
    color: var(--vscode-editor-foreground);
  }
  h1 { color: var(--vscode-textLink-foreground); }
  .status {
    padding: 10px;
    border-radius: 4px;
    background: var(--vscode-textBlockQuote-background);
    margin: 10px 0;
  }
  .port {
    font-family: var(--vscode-editor-font-family);
    background: var(--vscode-textCodeBlock-background);
    padding: 2px 6px;
    border-radius: 3px;
  }
  code {
    font-family: var(--vscode-editor-font-family);
    background: var(--vscode-textCodeBlock-background);
    padding: 2px 6px;
    border-radius: 3px;
  }")

(defn- flare-body []
  [:body
   [:h1 "Scittle Dev REPL"]
   [:div.status
    [:p "WebSocket port: " [:span.port (str websocket-port)]]]
   [:p "This webview hosts a Scittle runtime connected to Calva's "
    [:code connect-sequence] " relay."]
   [:p "To evaluate Scittle code:"]
   [:ol
    [:li "Use the " [:code session-key] " REPL session"]
    [:li "Evaluate ClojureScript code from any file"]
    [:li "Results execute in this Scittle environment"]]
   [:hr]
   [:p [:em "Tip: Keep this panel open while developing Scittle code."]]])

(defn open-scittle-flare!+ []
  (println "Opening Scittle flare webview...")
  (flare/flare!+
   {:html [:html
           [:head
            [:meta {:charset "UTF-8"}]
            [:title "Scittle Dev REPL"]
            [:style flare-css]
            [:script (str "var SCITTLE_NREPL_WEBSOCKET_PORT = " websocket-port ";
                          var SCITTLE_NREPL_WEBSOCKET_HOST = '127.0.0.1';")]
            [:script {:src "https://cdn.jsdelivr.net/npm/scittle@0.8.31/dist/scittle.js"
                      :type "application/javascript"}]
            [:script {:src "https://cdn.jsdelivr.net/npm/scittle@0.8.31/dist/scittle.nrepl.js"
                      :type "application/javascript"}]]
           (flare-body)]
    :key flare-key
    :title "Scittle Dev REPL"}))

(defn ^:async start!+
  "Connects the Scittle Dev REPL unless it is connected. Calva would prompt
   for another port when the WebSocket port is taken, and the flare would
   not follow it there, so a taken port gets a warning instead."
  []
  (cond
    (repl-connect/session-named? session-key) "already-connected"

    (await (port-listening?+ websocket-port))
    (do (vscode/window.showWarningMessage
         (str "Scittle Dev REPL: another process listens on port " websocket-port
              ". Stop it, then run the scittle_repl.cljs workspace script."))
        "port-taken")

    :else
    (let [connected+ (vscode/commands.executeCommand
                      "calva.connect" #js {:connectSequence connect-sequence})]
      (when (await (wait-for-port!+ websocket-port 10000))
        (flare/close! flare-key)
        (await (open-scittle-flare!+)))
      (await connected+)
      "ok")))

(defn stop!+ []
  (flare/close! flare-key))

(when (= (joyride/invoked-script) joyride/*file*)
  (start!+))

(comment
  ;; Manual control
  (start!+)
  (stop!+)

  ;; Test flare separately
  (open-scittle-flare!+)
  (flare/close! flare-key)

  ;; List active flares
  (flare/ls)
  :rcf)
