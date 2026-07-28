/**
 * Real-time Group Live Sync Listener using SockJS & STOMP
 */
let stompClient = null;

function connectGroupWebSocket(groupId, onMessageReceived) {
    const socket = new SockJS('/ws-smartbill');
    stompClient = Stomp.over(socket);

    // Disable excessive debug logs in production console
    stompClient.debug = null;

    stompClient.connect({}, function (frame) {
        console.log('Connected to WebSocket live channel for Group: ' + groupId);

        // Subscribe to group specific channel
        stompClient.subscribe('/topic/group/' + groupId, function (messageOutput) {
            const payload = JSON.parse(messageOutput.body);
            if (onMessageReceived && typeof onMessageReceived === 'function') {
                onMessageReceived(payload);
            }
        });
    }, function (error) {
        console.error('WebSocket connection error:', error);
    });
}

function sendGroupNotification(groupId, eventType, data) {
    if (stompClient && stompClient.connected) {
        stompClient.send("/app/group/" + groupId + "/notify", {}, JSON.stringify({
            eventType: eventType,
            data: data,
            timestamp: new Date().toISOString()
        }));
    }
}